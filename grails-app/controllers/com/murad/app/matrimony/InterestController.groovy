package com.murad.app.matrimony

import com.app.matrimony.InterestStatus
import grails.plugin.springsecurity.annotation.Secured

@Secured(['ROLE_USER'])
class InterestController {

  InterestService interestService

  def index() {
    redirect(action: 'received')
  }

  /**
   * Show received interests
   */
  def received() {
    Person person = request.getAttribute("currentPerson") as Person
    def interests = interestService.getReceivedInterests(params)
    def stats = interestService.getInterestStats(person)

    [interests: interests, stats: stats.received]
  }

  /**
   * Show sent interests
   */
  def sent() {
    Person person = request.getAttribute("currentPerson") as Person

    def interests = interestService.getSentInterests(params)
    def stats = interestService.getInterestStats(person)

    [interests: interests, stats: stats.sent]
  }

  /**
   * Send interest to a user
   */
  def send() {
    if (request.method == 'POST') {
      def result = interestService.sendInterest(params.long('receiverId'), params.message)

      if (result.success) {
        flash.message = result.message
        redirect(action: 'sent')
      } else {
        flash.error = result.message
        redirect(controller: 'user', action: 'show', id: params.receiverId)
      }
    } else {
      def receiver = User.get(params.long('receiverId'))
      if (!receiver) {
        flash.error = 'User not found'
        redirect(controller: 'user', action: 'search')
        return
      }
      [receiver: receiver]
    }
  }

  /**
   * Respond to an interest
   */
  def respond() {
    if (request.method == 'POST') {
      InterestStatus response = params.response as InterestStatus
      def result = interestService.respondToInterest(params.long('id'), response)

      flash.message = result.message
      if (!result.success) {
        flash.error = result.message
      }

      redirect(action: 'received')
    } else {
      def interest = Interest.get(params.long('id'))
      if (!interest) {
        flash.error = 'Interest not found'
        redirect(action: 'received')
        return
      }
      [interest: interest]
    }
  }

  /**
   * Withdraw sent interest
   */
  def withdraw() {
    def result = interestService.withdrawInterest(params.long('id'))

    flash.message = result.message
    if (!result.success) {
      flash.error = result.message
    }

    redirect(action: 'sent')
  }

  // ── AJAX endpoints ───────────────────────────────────────────────────────
  // All answer JSON  { success, message [, active] }  with a meaningful HTTP
  // status (200, 400, 401, 403, 404, 409, 422, 500). The Show Interest card button
  // maps that status to its snackbar colour and uses "active" (is the interest still on?) to re-sync itself.

  /**
   * AJAX endpoint to send interest.
   * Params: receiverId (or id) = profile's person id; message = optional text (max 500).
   */
  def sendAjax() {
    Long receiverId = params.long('receiverId') ?: params.long('id')
    Person person = request.getAttribute("currentPerson") as Person
    Map result = interestService.sendInterest(receiverId, params.message?.toString(), person)

    jsonResponse(payload(result), statusOf(result))
  }

  /**
   * AJAX endpoint to respond to interest
   */
  def respondAjax() {
    InterestStatus response
    try {
      response = params.response as InterestStatus
    } catch (Exception ignored) {
      response = null
    }

    Person person = request.getAttribute("currentPerson") as Person

    Map result = interestService.respondToInterest(params.long('id'), response, person)

    jsonResponse(payload(result), statusOf(result))
  }

  /**
   * AJAX endpoint to withdraw (revoke) sent interest.
   * Params: receiverId = person id of the profile the interest was shown to
   *         (what the card button sends), or id = the interest's own id.
   */
  def withdrawAjax() {
    Person person = request.getAttribute("currentPerson") as Person
    Map result = params.long('receiverId')
      ? interestService.withdrawInterestByReceiver(params.long('receiverId'), person)
      : interestService.withdrawInterest(params.long('id'))

    jsonResponse(payload(result), statusOf(result))
  }

  // ── helpers ──────────────────────────────────────────────────────────────

  /** Only plain values go over the wire - never the Interest domain object or its errors. */
  private static Map payload(Map result) {
    Map body = [success: result.success as boolean, message: result.message?.toString()]
    if (result.containsKey('interested')) {
      body.active = result.interested as boolean
    }
    return body
  }

  private static int statusOf(Map result) {
    (result.code ?: (result.success ? 200 : 400)) as int
  }

  /**
   * JSON body + HTTP status. The options map goes FIRST: respond(body, [status: n])
   * with two Maps would read the body as the options (see SearchController.jsonResponse).
   */
  private void jsonResponse(Map body, int status) {
    respond([status: status, formats: ['json']], body)
  }
}
