package com.murad.app.matrimony

import grails.gorm.PagedResultList
import grails.gorm.transactions.Transactional

/**
 * Every mutating method returns a Map with:
 *   success : boolean
 *   code    : machine-readable outcome, mapped to an HTTP status by ShortlistController
 *   message : text that is safe to show to the user
 *
 * Codes: ADDED, REMOVED, UPDATED, CLEARED (success)
 *        INVALID_REQUEST, NOT_FOUND, ALREADY_SHORTLISTED, SELF_SHORTLIST,
 *        VALIDATION_FAILED, ERROR (failure)
 */
@Transactional
class ShortlistService {

  /**
   * Add a user to current user's shortlist
   */
  def addToShortlist(Person currentUser, Person userToShortlist, String notes = null) {
    if (!currentUser || !userToShortlist) {
      return [success: false, code: 'INVALID_REQUEST', message: 'Both profiles are required to shortlist someone']
    }

    try {
      // Check if trying to shortlist self
      if (currentUser.id == userToShortlist.id) {
        return [success: false, code: 'SELF_SHORTLIST', message: 'You cannot shortlist your own profile']
      }

      // Check if already shortlisted
      if (isShortlisted(currentUser, userToShortlist)) {
        return [success: false, code: 'ALREADY_SHORTLISTED', message: 'Profile is already in your shortlist']
      }

      Shortlist shortlist = new Shortlist(
        user: currentUser,
        shortlistedUser: userToShortlist,
        notes: notes
      )

      if (shortlist.validate() && shortlist.save(flush: true)) {
        return [success: true, code: 'ADDED', message: 'Profile added to shortlist successfully', shortlist: shortlist]
      } else {
        return [
          success: false,
          code   : 'VALIDATION_FAILED',
          message: 'Failed to add profile to shortlist',
          errors : shortlist.errors.fieldErrors.collect { [field: it.field, code: it.code] }
        ]
      }
    } catch (Exception e) {
      log.error("Error adding to shortlist: ${e.message}", e)
      return [success: false, code: 'ERROR', message: 'An error occurred while adding to shortlist']
    }
  }

  /**
   * Remove a user from current user's shortlist
   */
  def removeFromShortlist(Person currentUser, Person userToRemove) {
    try {
      Shortlist shortlist = Shortlist.findByUserAndShortlistedUser(currentUser, userToRemove)
      if (shortlist) {
        shortlist.delete(flush: true)
        return [success: true, code: 'REMOVED', message: 'Profile removed from shortlist successfully']
      } else {
        return [success: false, code: 'NOT_FOUND', message: 'Profile not found in shortlist']
      }
    } catch (Exception e) {
      log.error("Error removing from shortlist: ${e.message}", e)
      return [success: false, code: 'ERROR', message: 'An error occurred while removing from shortlist']
    }
  }

  /**
   * Check if a user is shortlisted by current user
   */
  boolean isShortlisted(Person currentUser, Person userToCheck) {
    return Shortlist.countByUserAndShortlistedUser(currentUser, userToCheck) > 0
  }

  /**
   * Get user's shortlist with pagination
   */
  PagedResultList getShortlist(Person currentUser, Map params = [:]) {
    // Validate required parameter
    if (!currentUser) {
      throw new IllegalArgumentException("Current user cannot be null")
    }

    // Set default pagination parameters
    def max = params.max as Integer ?: 10
    def offset = params.offset as Integer ?: 0
    def sort = params.sort ?: 'dateCreated'
    def order = params.order ?: 'desc'

    // Validate sort parameter to prevent SQL injection
    def validSortFields = ['dateCreated', 'lastUpdated', 'notes']
    if (!(sort in validSortFields)) {
      sort = 'dateCreated'
    }

    // Validate order parameter
    def validOrders = ['asc', 'desc']
    if (!(order.toLowerCase() in validOrders)) {
      order = 'desc'
    }

    // Build the where query
    def query = Shortlist.where {
      user == currentUser
    }

    // Apply sorting and pagination
    def results = query.list(
      max: max,
      offset: offset,
      sort: sort,
      order: order,
      fetch: [shortlistedUser: 'join']  // Eager fetch to avoid N+1 queries
    )

    return results
  }

  /**
   * Get count of user's shortlisted profiles
   */
  int getShortlistCount(Person currentUser) {
    return Shortlist.countByUser(currentUser)
  }

  /**
   * Get users who have shortlisted the current user
   */
  PagedResultList getUsersWhoShortlistedMe(Person currentUser, Map params = [:]) {
    def query = Shortlist.where {
      shortlistedUser == currentUser
    }

    def sort = params.sort ?: 'dateCreated'
    def order = params.order ?: 'desc'

    return query.list(
      max: params.max ?: 10,
      offset: params.offset ?: 0,
      sort: sort,
      order: order
    )
  }

  /**
   * Update notes for a shortlisted profile
   */
  def updateShortlistNotes(Person currentUser, Person shortlistedUser, String newNotes) {
    try {
      Shortlist shortlist = Shortlist.findByUserAndShortlistedUser(currentUser, shortlistedUser)
      if (!shortlist) {
        return [success: false, code: 'NOT_FOUND', message: 'Profile not found in shortlist']
      }

      shortlist.notes = newNotes
      if (shortlist.save(flush: true)) {
        return [success: true, code: 'UPDATED', message: 'Notes updated successfully']
      } else {
        return [
          success: false,
          code   : 'VALIDATION_FAILED',
          message: 'Notes could not be saved',
          errors : shortlist.errors.fieldErrors.collect { [field: it.field, code: it.code] }
        ]
      }
    } catch (Exception e) {
      log.error("Error updating shortlist notes: ${e.message}", e)
      return [success: false, code: 'ERROR', message: 'An error occurred while updating notes']
    }
  }

  /**
   * Clear all shortlist entries for a user
   */
  def clearShortlist(Person currentUser) {
    try {
      def deletedCount = Shortlist.where {
        user == currentUser
      }.deleteAll()

      return [success: true, code: 'CLEARED', message: "Cleared ${deletedCount} profiles from shortlist"]
    } catch (Exception e) {
      log.error("Error clearing shortlist: ${e.message}", e)
      return [success: false, code: 'ERROR', message: 'An error occurred while clearing shortlist']
    }
  }
}
