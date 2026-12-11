package com.murad.app.matrimony

import com.app.matrimony.InterestStatus
import grails.gorm.transactions.Transactional

@Transactional
class InterestService {

  static final int MAX_MESSAGE_LENGTH = 500

  NotificationService notificationService

  /**
   * Send interest with real-time notification.
   *
   * Every result map carries: success, message, code (the HTTP status the AJAX
   * endpoint answers with). 'interested' (true/false) tells the caller what the
   * server thinks the current state is, so the button can re-sync after a failure.
   * A previously WITHDRAWN interest is re-activated instead of creating a duplicate.
   */
  def sendInterest(Long receiverId, String message = null, Person sender) {
    if (!sender) {
      return failure('Your session has expired. Please sign in again.', 401)
    }

    Person receiver = receiverId != null ? Person.get(receiverId) : null
    if (!receiver) {
      return failure('User not found', 404)
    }

    if (sender.id == receiver.id) {
      return failure('Cannot send interest to yourself', 400)
    }

    String text = message?.trim()
    if (!text) text = null
    if (text && text.length() > MAX_MESSAGE_LENGTH) {
      return failure("Message can't exceed ${MAX_MESSAGE_LENGTH} characters.".toString(), 422)
    }

    // Check if interest already exists
    Interest interest = Interest.findBySenderAndReceiver(sender, receiver)
    if (interest && interest.status != InterestStatus.WITHDRAWN) {
      return failure('Interest already sent to this user', 409, true)
    }

    try {
      if (interest) {
        // Re-send after a revoke: reuse the row
        interest.status = InterestStatus.PENDING
        interest.message = text
        interest.respondedDate = null
      } else {
        interest = new Interest(
          sender: sender,
          receiver: receiver,
          message: text,
          status: InterestStatus.PENDING
        )
      }

      if (interest.save(flush: true)) {
        // Send real-time notification; a notification failure must not undo the interest
        try {
          notificationService.sendInterestReceivedNotification(interest)
        } catch (Exception ne) {
          log.warn("Interest ${interest.id} saved, but notification failed: ${ne.message}")
        }

        return [success: true, message: 'Interest sent successfully', code: 200, interested: true, interest: interest]
      } else {
        return failure('Failed to send interest', 422, false, interest.errors)
      }
    } catch (Exception e) {
      log.error("Error sending interest: ${e.message}", e)
      return failure('An error occurred while sending interest', 500)
    }
  }

  /**
   * Respond to interest with real-time notification
   */
  def respondToInterest(Long interestId, InterestStatus response, Person currentUser) {
    if (!currentUser) {
      return failure('Your session has expired. Please sign in again.', 401)
    }

    if (!response) {
      return failure('Invalid response', 400)
    }

    Interest interest = interestId != null ? Interest.get(interestId) : null

    if (!interest) {
      return failure('Interest not found', 404)
    }

    if (interest.receiver.id != currentUser.id) {
      return failure('Unauthorized to respond to this interest', 403)
    }

    if (interest.status != InterestStatus.PENDING) {
      return failure('Interest has already been responded to', 409)
    }

    try {
      interest.status = response
      interest.respondedDate = new Date()

      if (interest.save(flush: true)) {
        // Send real-time notification to sender
        try {
          notificationService.sendInterestResponseNotification(interest)
        } catch (Exception ne) {
          log.warn("Interest ${interest.id} response saved, but notification failed: ${ne.message}")
        }

        return [success: true, message: "Interest ${response.value} successfully".toString(), code: 200, interest: interest]
      } else {
        return failure('Failed to respond to interest', 422, null, interest.errors)
      }
    } catch (Exception e) {
      log.error("Error responding to interest: ${e.message}", e)
      return failure('An error occurred while responding to interest', 500)
    }
  }

  /**
   * Withdraw sent interest (by interest id)
   */
  def withdrawInterest(Long interestId, Person currentUser) {
    if (!currentUser) {
      return failure('Your session has expired. Please sign in again.', 401)
    }

    Interest interest = interestId != null ? Interest.get(interestId) : null
    if (!interest) {
      return failure('Interest not found', 404)
    }

    return performWithdraw(interest, currentUser)
  }

  /**
   * Withdraw (revoke) the current person's active interest in the given receiver.
   * Used by the search-result card button, which only knows the profile's person id.
   */
  def withdrawInterestByReceiver(Long receiverId, Person currentUser) {
    if (!currentUser) {
      return failure('Your session has expired. Please sign in again.', 401)
    }

    Interest interest = receiverId == null ? null : Interest.find(
      'from Interest i where i.sender = :sender and i.receiver.id = :receiverId and i.status <> :withdrawn',
      [sender: currentUser, receiverId: receiverId, withdrawn: InterestStatus.WITHDRAWN]
    )
    if (!interest) {
      return failure('No active interest found for this user', 404, false)
    }

    return performWithdraw(interest, currentUser)
  }

  private Map performWithdraw(Interest interest, Person currentUser) {
    if (interest.sender.id != currentUser.id) {
      return failure('Unauthorized to withdraw this interest', 403)
    }

    if (interest.status != InterestStatus.PENDING) {
      return failure('Can only withdraw pending interests', 409, true)
    }

    try {
      interest.status = InterestStatus.WITHDRAWN

      if (interest.save(flush: true)) {
        return [success: true, message: 'Interest withdrawn successfully', code: 200, interested: false]
      } else {
        return failure('Failed to withdraw interest', 422, true, interest.errors)
      }
    } catch (Exception e) {
      log.error("Error withdrawing interest: ${e.message}", e)
      return failure('An error occurred while withdrawing interest', 500)
    }
  }

  /**
   * Which of the given profiles has the sender shown (and not withdrawn) interest in?
   * One query for the whole result list, so the search page can render the
   * Show Interest buttons in their correct state on load.
   */
  @Transactional(readOnly = true)
  Set<Long> getInterestedReceiverIds(Person sender, Collection<Long> receiverIds) {
    List<Long> ids = (receiverIds?.findAll { it != null } ?: []).unique() as List<Long>
    if (!sender || !ids) {
      return [] as Set<Long>
    }

    List found = Interest.executeQuery(
      'select i.receiver.id from Interest i where i.sender = :sender and i.status <> :withdrawn and i.receiver.id in (:ids)',
      [sender: sender, withdrawn: InterestStatus.WITHDRAWN, ids: ids]
    )
    return found.collect { it as Long } as Set<Long>
  }

  /**
   * Get received interests for current user
   */
  def getReceivedInterests(Map params = [:], Person currentUser) {
    def criteria = Interest.createCriteria()
    def interests = criteria.list(params) {
      eq('receiver', currentUser)
      if (params.status) {
        eq('status', params.status)
      }
      order('dateCreated', 'desc')
    }

    return interests
  }

  /**
   * Get sent interests for current user
   */
  def getSentInterests(Map params = [:], Person currentUser) {
    def criteria = Interest.createCriteria()
    def interests = criteria.list(params) {
      eq('sender', currentUser)
      if (params.status) {
        eq('status', params.status)
      }
      order('dateCreated', 'desc')
    }

    return interests
  }

  /**
   * Get interest statistics for current user
   */
  def getInterestStats(Person currentUser) {
    def sentStats = Interest.createCriteria().list {
      eq('sender', currentUser)
      projections {
        groupProperty('status')
        count('status')
      }
    }

    def receivedStats = Interest.createCriteria().list {
      eq('receiver', currentUser)
      projections {
        groupProperty('status')
        count('status')
      }
    }

    return [
      sent    : sentStats.collectEntries { [it[0], it[1]] },
      received: receivedStats.collectEntries { [it[0], it[1]] }
    ]
  }

  private Map failure(String message, int code, Boolean interested = null, def errors = null) {
    Map result = [success: false, message: message, code: code]
    if (interested != null) result.interested = interested
    if (errors != null) result.errors = errors
    return result
  }

  private void sendInterestNotification(Interest interest) {
    // Implement notification logic (email, SMS, push notification)
    log.info("Interest notification sent to ${interest.receiver.email}")
  }

  private void sendResponseNotification(Interest interest) {
    // Implement notification logic for interest response
    log.info("Interest response notification sent to ${interest.sender.email}")
  }

}
