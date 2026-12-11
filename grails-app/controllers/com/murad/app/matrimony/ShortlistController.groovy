package com.murad.app.matrimony

import grails.plugin.springsecurity.annotation.Secured
import org.springframework.http.HttpStatus

/**
 * AJAX actions (add, remove, checkStatus, updateNotes, count) always answer
 * with a JSON body {success, code, message, ...} and a meaningful HTTP status:
 *
 *   200 OK                    removed / updated / cleared / read
 *   201 Created               profile added to the shortlist
 *   400 Bad Request           missing or malformed id
 *   401 Unauthorized          no signed-in person
 *   404 Not Found             target profile (or shortlist entry) does not exist
 *   405 Method Not Allowed    add called with anything but POST
 *   409 Conflict              already shortlisted
 *   422 Unprocessable Entity  cannot shortlist yourself / validation failed
 *   500 Internal Server Error unexpected failure (details only in the log)
 *
 * The glass2:userCardButton ajax="true" script turns these statuses into
 * snackbars (2xx green, 400/401/405/409/422/429 amber, everything else red).
 */
@Secured(['ROLE_USER'])
class ShortlistController {

  // A state-changing action must not be reachable with a plain GET link.
  static allowedMethods = [add: 'POST']

  def shortlistService
  def springSecurityService

  /** ShortlistService result code -> HTTP status. */
  private static final Map<String, HttpStatus> CODE_TO_STATUS = [
    ADDED              : HttpStatus.CREATED,
    REMOVED            : HttpStatus.OK,
    UPDATED            : HttpStatus.OK,
    CLEARED            : HttpStatus.OK,
    INVALID_REQUEST    : HttpStatus.BAD_REQUEST,
    NOT_FOUND          : HttpStatus.NOT_FOUND,
    ALREADY_SHORTLISTED: HttpStatus.CONFLICT,
    SELF_SHORTLIST     : HttpStatus.UNPROCESSABLE_ENTITY,
    VALIDATION_FAILED  : HttpStatus.UNPROCESSABLE_ENTITY,
    ERROR              : HttpStatus.INTERNAL_SERVER_ERROR
  ]

  /**
   * Display user's shortlist
   */
  def index() {
    def currentUser = springSecurityService.currentUser
    def shortlist = shortlistService.getShortlist(currentUser, params)
    def shortlistCount = shortlistService.getShortlistCount(currentUser)

    [shortlist: shortlist, shortlistCount: shortlistCount]
  }

  /**
   * Add user to shortlist (AJAX, POST)
   */
  def add() {
    try {
      Person person = requireCurrentPerson()
      if (!person) return

      Person userToShortlist = requireTarget('The profile you tried to shortlist no longer exists')
      if (!userToShortlist) return

      renderResult(shortlistService.addToShortlist(person, userToShortlist, params.notes as String))
    } catch (Exception e) {
      log.error("Shortlist add failed: ${e.message}", e)
      renderError(HttpStatus.INTERNAL_SERVER_ERROR, 'ERROR', 'Something went wrong while shortlisting this profile')
    }
  }

  /**
   * Remove user from shortlist (AJAX)
   */
  def remove() {
    try {
      Person person = requireCurrentPerson()
      if (!person) return

      Person userToRemove = requireTarget('The profile you tried to remove no longer exists')
      if (!userToRemove) return

      renderResult(shortlistService.removeFromShortlist(person, userToRemove))
    } catch (Exception e) {
      log.error("Shortlist remove failed: ${e.message}", e)
      renderError(HttpStatus.INTERNAL_SERVER_ERROR, 'ERROR', 'Something went wrong while removing this profile')
    }
  }

  /**
   * Check if user is shortlisted (AJAX)
   */
  def checkStatus() {
    try {
      Person person = requireCurrentPerson()
      if (!person) return

      Person userToCheck = requireTarget('That profile no longer exists')
      if (!userToCheck) return

      renderJson(HttpStatus.OK, [
        success    : true,
        code       : 'OK',
        message    : 'Shortlist status loaded',
        shortlisted: shortlistService.isShortlisted(person, userToCheck)
      ])
    } catch (Exception e) {
      log.error("Shortlist status check failed: ${e.message}", e)
      renderError(HttpStatus.INTERNAL_SERVER_ERROR, 'ERROR', 'Something went wrong while checking the shortlist')
    }
  }

  /**
   * Update shortlist notes (AJAX)
   */
  def updateNotes() {
    try {
      Person person = requireCurrentPerson()
      if (!person) return

      Person shortlistedUser = requireTarget('That profile no longer exists')
      if (!shortlistedUser) return

      renderResult(shortlistService.updateShortlistNotes(person, shortlistedUser, params.notes as String))
    } catch (Exception e) {
      log.error("Shortlist notes update failed: ${e.message}", e)
      renderError(HttpStatus.INTERNAL_SERVER_ERROR, 'ERROR', 'Something went wrong while saving the notes')
    }
  }

  /**
   * Show users who shortlisted current user
   */
  def shortlistedBy() {
    def currentUser = springSecurityService.currentUser
    def shortlistedBy = shortlistService.getUsersWhoShortlistedMe(currentUser, params)

    [shortlistedBy: shortlistedBy]
  }

  /**
   * Clear entire shortlist
   */
  def clear() {
    def currentUser = springSecurityService.currentUser
    def result = shortlistService.clearShortlist(currentUser)

    if (result.success) {
      flash.message = result.message
    } else {
      flash.error = result.message
    }

    redirect(action: 'index')
  }

  /**
   * Get shortlist count for current user (AJAX)
   */
  def count() {
    try {
      Person person = requireCurrentPerson()
      if (!person) return

      renderJson(HttpStatus.OK, [
        success: true,
        code   : 'OK',
        message: 'Shortlist count loaded',
        count  : shortlistService.getShortlistCount(person)
      ])
    } catch (Exception e) {
      log.error("Shortlist count failed: ${e.message}", e)
      renderError(HttpStatus.INTERNAL_SERVER_ERROR, 'ERROR', 'Something went wrong while counting the shortlist')
    }
  }

  // ── helpers (private = never exposed as actions) ───────────────────────

  /**
   * The signed-in person: the 'currentPerson' request attribute set by the
   * interceptor, else the Spring Security principal when that is a Person.
   */
  private Person resolveCurrentPerson() {
    def fromRequest = request.getAttribute('currentPerson')
    if (fromRequest instanceof Person) return (Person) fromRequest

    def fromSecurity = springSecurityService.currentUser
    return (fromSecurity instanceof Person) ? (Person) fromSecurity : null
  }

  /** Returns the signed-in person, or renders 401 and returns null. */
  private Person requireCurrentPerson() {
    Person person = resolveCurrentPerson()
    if (!person) {
      renderError(HttpStatus.UNAUTHORIZED, 'NOT_AUTHENTICATED', 'Please sign in to continue')
    }
    return person
  }

  /**
   * Returns the person named by params.userId (or params.id), or renders
   * 400 (missing/invalid id) / 404 (no such person) and returns null.
   */
  private Person requireTarget(String notFoundMessage) {
    Long targetId = params.long('userId') ?: params.long('id')
    if (targetId == null) {
      renderError(HttpStatus.BAD_REQUEST, 'INVALID_REQUEST', 'A valid profile id is required')
      return null
    }

    Person target = Person.get(targetId)
    if (!target) {
      renderError(HttpStatus.NOT_FOUND, 'NOT_FOUND', notFoundMessage)
    }
    return target
  }

  /** Maps a ShortlistService result to an HTTP status and answers with it as JSON. */
  private void renderResult(Map result) {
    HttpStatus status = CODE_TO_STATUS[result?.code as String] ?:
      (result?.success ? HttpStatus.OK : HttpStatus.INTERNAL_SERVER_ERROR)

    // Whitelist what leaves the server: never serialise the Shortlist/Person domain objects.
    Map body = [
      success: result?.success ? true : false,
      code   : result?.code,
      message: result?.message
    ]
    if (result?.shortlist?.id) body.shortlistId = result.shortlist.id
    if (result?.errors) body.errors = result.errors

    renderJson(status, body)
  }

  private void renderError(HttpStatus status, String code, String message) {
    renderJson(status, [success: false, code: code, message: message])
  }

  /**
   * The single exit point for every AJAX answer, via respond(). formats: ['json']
   * pins the body to JSON whatever the Accept header says, so the userCardButton
   * fetch() script always gets {success, code, message, ...} with the right status.
   */
  private void renderJson(HttpStatus status, Map body) {
    response.setHeader('Cache-Control', 'no-store')
    respond(body, status: status, formats: ['json'])
  }
}
