package com.murad.app.matrimony

import grails.gorm.transactions.Transactional
import grails.plugin.springsecurity.annotation.Secured
import grails.validation.ValidationException
import org.grails.web.json.JSONObject

class SearchController {

  // respond() negotiates the format; pin it to JSON so a missing or odd Accept header can't produce a 406
  static responseFormats = ['json']

  def searchService
  def religionService
  def additionalSpouseDetailsService
  def countriesService
  def springSecurityService

  @Secured(['ROLE_USER'])
  def index() {
    Person person = resolveCurrentPerson()
    def religions = religionService.getReligionsWithCaste()

    def spouseDetails = person?.spouseDetails
    if (!spouseDetails) {
      log.warn("No spouse details found for person: ${person?.id}")
    }

    def spouseFamilyPreferences = person?.spouseFamilyDetails
    if (!spouseFamilyPreferences) {
      log.warn("No spouse family preferences found for person: ${person?.id}")
    }

    def countries = countriesService.getCountries()

    return [spouseDetails          : spouseDetails,
            spouseFamilyPreferences: spouseFamilyPreferences,
            additionalSpouseDetails: person?.additionalSpouseDetails,
            religions              : religions,
            educations             : additionalSpouseDetailsService.getEducations(),
            countries              : countries]
  }

  @Secured(['ROLE_USER'])
  def search() {
    Person person = resolveCurrentPerson()
    if (!person) {
      jsonResponse([success: false, message: "Your session has expired. Please sign in again."], 401)
      return
    }

    def body = request.JSON
    Map spouseDetails = asMap(body?.spouseDetails)
    Map spouseFamilyPreferences = asMap(body?.spouseFamilyPreferences)
    Map additionalSpouseDetails = asMap(body?.additionalSpouseDetails)

    Map result
    try {
      result = searchService.search(spouseDetails, spouseFamilyPreferences, additionalSpouseDetails, person)
    } catch (Exception e) {
      log.error("Search failed for person ${person.id}", e)
      jsonResponse([success: false, message: "Search failed. Please try again."], 500)
      return
    }

    if (!result.success) {
      jsonResponse([success: false, message: result.errors ? result.errors.join(' ') : "Please check your search criteria."], 400)
      return
    }

    // The results page is a separate request, so keep what it needs in the session
    session.searchResult = result.results
    session.searchWarnings = result.warnings

    int count = result.results.size()
    if (count < 1) {
      jsonResponse([success : true,
                    message : "No profiles match your search yet.",
                    count   : count,
                    warnings: result.warnings], 200)
    } else {
      jsonResponse([success    : true,
                    message    : "Found ${count} matching profile${count == 1 ? '' : 's'}.".toString(),
                    count      : count,
                    warnings   : result.warnings,
                    redirectUrl: createLink(action: 'searchResults', params: [slot: "${request.getAttribute('currentSlot')}"])], 200)
    }
  }

  @Secured(['ROLE_USER'])
  def searchResults() {
    // Always give the view a list: a null here caused searchResult.size() to blow up the page
    return [searchResult  : (session.searchResult ?: []),
            searchWarnings: (session.searchWarnings ?: []),
            religions     : religionService.getReligionsWithCaste()]
  }

  @Secured(['ROLE_USER'])
  @Transactional
  def saveSpouseDetails() {
    try {
      Person person = resolveCurrentPerson()
      if (!person) {
        jsonResponse([success: false, message: "Your session has expired. Please sign in again."], 401)
        return
      }

      SpouseDetails spouseDetails = person.spouseDetails ?: new SpouseDetails()
      List<String> fields = ['minAge', 'maxAge', 'religion', 'caste', 'smokingHabit', 'drinkingHabit']

      bindData(spouseDetails, requestData(), [include: fields])

      // The preferred gender is always the opposite of the person's own
      spouseDetails.gender = person?.personDetails?.gender == 'Female' ? 'Male' : 'Female'

      spouseDetails.person = person
      person.spouseDetails = spouseDetails

      ['religion', 'caste', 'smokingHabit', 'drinkingHabit'].each { field ->
        if (!spouseDetails[field]) {
          spouseDetails[field] = ''
        }
      }

      if (!person.validate()) {
        jsonResponse([success: false, message: "Validation failed", errors: errorText(person)], 400)
        return
      }

      person.save(flush: true, failOnError: true)
      session.personId = person.id

      jsonResponse([success: true, message: "Spouse details saved successfully!"], 200)
    } catch (ValidationException e) {
      jsonResponse([success: false, message: "Failed to save spouse details", errors: errorText(e)], 400)
    } catch (Exception e) {
      log.error("Error saving spouse details", e)
      jsonResponse([success: false, message: "An unexpected error occurred: ${e.message}".toString()], 500)
    }
  }

  @Secured(['ROLE_USER'])
  @Transactional
  def saveSpouseFamilyDetails() {
    try {
      Person person = resolveCurrentPerson()
      if (!person) {
        jsonResponse([success: false, message: "Your session has expired. Please sign in again."], 401)
        return
      }

      SpouseFamilyDetails spouseFamilyDetails = person.spouseFamilyDetails ?: new SpouseFamilyDetails()
      List<String> fields = ['maritalStatus', 'children', 'childrenStatus', 'height', 'weight',
                             'familyStatus', 'familyType', 'familyValues', 'disabilities']

      bindData(spouseFamilyDetails, requestData(), [include: fields])

      fields.each { field ->
        if (!spouseFamilyDetails[field]) {
          spouseFamilyDetails[field] = ''
        }
      }

      spouseFamilyDetails.person = person
      person.spouseFamilyDetails = spouseFamilyDetails

      if (!person.validate()) {
        jsonResponse([success: false, message: "Validation failed", errors: errorText(person)], 400)
        return
      }

      person.save(flush: true, failOnError: true)
      session.personId = person.id

      jsonResponse([success: true, message: "Spouse family preferences saved successfully!"], 200)
    } catch (ValidationException e) {
      jsonResponse([success: false, message: "Failed to save spouse family preferences", errors: errorText(e)], 400)
    } catch (Exception e) {
      log.error("Error saving spouse family details", e)
      jsonResponse([success: false, message: "An unexpected error occurred: ${e.message}".toString()], 500)
    }
  }

  @Secured(['ROLE_USER'])
  @Transactional
  def saveAdditionalSpouseDetails() {
    try {
      Person person = resolveCurrentPerson()
      if (!person) {
        jsonResponse([success: false, message: "Your session has expired. Please sign in again."], 401)
        return
      }

      AdditionalSpouseDetails additionalSpouseDetails = person.additionalSpouseDetails ?: new AdditionalSpouseDetails()
      List<String> fields = ['education', 'profession', 'salary', 'salaryFor', 'workLocation', 'workingCountry']

      bindData(additionalSpouseDetails, requestData(), [include: fields])

      fields.each { field ->
        if (!additionalSpouseDetails[field]) {
          additionalSpouseDetails[field] = ''
        }
      }

      additionalSpouseDetails.person = person
      person.additionalSpouseDetails = additionalSpouseDetails

      if (!person.validate()) {
        jsonResponse([success: false, message: "Validation failed", errors: errorText(person)], 400)
        return
      }

      person.save(flush: true, failOnError: true)
      session.personId = person.id

      jsonResponse([success: true, message: "Additional spouse details saved successfully!"], 200)
    } catch (ValidationException e) {
      jsonResponse([success: false, message: "Failed to save additional spouse details", errors: errorText(e)], 400)
    } catch (Exception e) {
      log.error("Error saving additional spouse details", e)
      jsonResponse([success: false, message: "An unexpected error occurred: ${e.message}".toString()], 500)
    }
  }

  // ── helpers ──────────────────────────────────────────────────────────────

  /**
   * Sends a JSON body with the given HTTP status, via respond().
   *
   * respond(body, [status: n]) is a trap when body is a Map: Groovy dispatches two
   * Map arguments to respond(Map namedArgs, Object value), so the first map is read
   * as the options and [status: n] is rendered as the body ({"status":200}, no message).
   * Passing the options first makes that dispatch explicit and correct.
   */
  private void jsonResponse(Map body, int status) {
    respond([status: status], body)
  }

  /**
   * The index action and the old search action read "currentPerson", while the
   * save actions read "person". Look in both, then ask Spring Security.
   */
  private Person resolveCurrentPerson() {
    def person = request.getAttribute('currentPerson') ?: request.getAttribute('person')
    if (!person) {
      try {
        person = springSecurityService?.currentUser
      } catch (Exception e) {
        log.warn("Could not resolve current user from Spring Security: ${e.message}")
      }
    }
    return person as Person
  }

  /** JSON null arrives as JSONObject.NULL, which isn't a Map. */
  private static Map asMap(def value) {
    (value instanceof Map) ? (value as Map) : [:]
  }

  /**
   * The page posts a JSON body; fall back to normal form params so older
   * callers keep working. JSON nulls become real nulls before binding.
   */
  private Map requestData() {
    def source = request.JSON ?: params
    Map clean = [:]
    source.each { key, value ->
      clean[key as String] = JSONObject.NULL.equals(value) ? null : value
    }
    return clean
  }

  private String errorText(def withErrors) {
    def errors = (withErrors instanceof ValidationException) ? withErrors.errors : withErrors.errors
    errors.allErrors.collect { message(error: it) }.join(', ')
  }
}
