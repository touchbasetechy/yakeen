package com.murad.app.matrimony

import grails.gorm.transactions.Transactional
import groovy.sql.Sql
import groovy.util.logging.Slf4j

import javax.sql.DataSource

@Slf4j
@Transactional(readOnly = true)
class SearchService {

  private static final String DOESNT_MATTER = "Doesn't Matter"
  private static final int DEFAULT_MIN_AGE = 18
  private static final int DEFAULT_MAX_AGE = 100
  private static final int MAX_RESULTS = 200

  /**
   * Spouse-preference key -> column on person_details (alias pd).
   * These are the ONLY preference columns that exist on person_details today
   * (dob, age, gender, religion, caste, smoking_habit, drinking_habit).
   */
  private static final Map<String, String> PERSON_DETAILS_FILTERS = [
    religion    : 'pd.religion',
    caste       : 'pd.caste',
    smokingHabit: 'pd.smoking_habit'
//    drinkingHabit: 'pd.drinking_habit'
  ]

  /**
   * Preferences that belong to other tables (family / education / professional
   * details). They are not part of person_details, so they cannot be matched by
   * this query yet. When one is filled in we tell the caller instead of
   * silently dropping it. Height / weight sliders are left out on purpose:
   * they usually carry default values and would trigger the warning every time.
   */
  private static final List<String> FAMILY_KEYS = [
    'maritalStatus', 'children', 'childrenStatus',
    'familyStatus', 'familyType', 'familyValues', 'disabilities'
  ]
  private static final List<String> ADDITIONAL_KEYS = [
    'education', 'profession', 'salary', 'salaryFor', 'workLocation', 'workingCountry'
  ]

  DataSource dataSource

  /**
   * @return [success: boolean, results: List<Map>, warnings: List<String>, errors: List<String>]
   */
  Map search(Map spouseDetails, Map spouseFamilyPreferences, Map additionalSpouseDetails, Person person) {
    if (!person) {
      log.warn "Search called without a person"
      return failure("We couldn't identify you. Please sign in again.")
    }

    spouseDetails = spouseDetails ?: [:]
    spouseFamilyPreferences = spouseFamilyPreferences ?: [:]
    additionalSpouseDetails = additionalSpouseDetails ?: [:]

    // Age range
    Integer minAge = parseAge(spouseDetails.minAge, DEFAULT_MIN_AGE)
    Integer maxAge = parseAge(spouseDetails.maxAge, DEFAULT_MAX_AGE)
    if (minAge > maxAge) {
      return failure("Minimum age can't be greater than maximum age.")
    }

    // Look for the opposite gender of the searcher; fall back to the radio the user picked
    PersonDetails personDetails = PersonDetails.findByPerson(person)
    String ownGender = personDetails.gender
    String wantedGender = oppositeGender(ownGender) ?: cleanString(spouseDetails.gender)

    // Clauses and bind values are built together so they can never get out of step
    List<String> where = []
    List<Object> params = []

    where << 'p.id <> ?'
    params << person.id

    where << 'p.enabled = true'

    where << 'pd.age BETWEEN ? AND ?'
    params << minAge
    params << maxAge

//    if (wantedGender) {
//      where << 'LOWER(pd.gender) = ?'
//      params << wantedGender.toLowerCase()
//    }

//    PERSON_DETAILS_FILTERS.each { String key, String column ->
//      String value = textValue(spouseDetails, key)
//      if (value) {
//        where << "${column} = ?".toString()
//        params << value
//      }
//    }

    String query = """
      SELECT
          p.id,
          p.first_name,
          p.last_name,
          p.e_mail,
          pd.age,
          pd.gender,
          pd.religion,
          pd.caste,
          pd.smoking_habit,
          pd.drinking_habit
      FROM person p
      INNER JOIN person_details pd ON pd.person_id = p.id
      WHERE ${where.join(' AND ')}
      ORDER BY p.id
      LIMIT ${MAX_RESULTS}
    """.stripIndent().toString()

    log.debug "Executing search query: ${query}"
    log.debug "Executing search query with params: ${params}"

    Sql sql = new Sql(dataSource)
    try {
      // Plain, serializable maps so the list can live in the HTTP session
      List<Map> rows = sql.rows(query, params).collect { new LinkedHashMap<String, Object>(it as Map) }
      return [success: true, results: rows, warnings: ignoredPreferenceWarnings(spouseFamilyPreferences, additionalSpouseDetails), errors: []]
    } catch (Exception e) {
      log.error "Error executing search query", e
      throw e
    } finally {
      sql.close()
    }
  }

  // ── helpers ────────────────────────────────────────────────────────────

  private static Map failure(String message) {
    [success: false, results: [], warnings: [], errors: [message]]
  }

  private static String oppositeGender(String gender) {
    switch (gender?.trim()?.toLowerCase()) {
      case 'male': return 'female'
      case 'female': return 'male'
      default: return null
    }
  }

  private List<String> ignoredPreferenceWarnings(Map family, Map additional) {
    List<String> warnings = []
    if (FAMILY_KEYS.any { textValue(family, it) }) {
      warnings << "Family preferences are saved, but they don't filter the results yet."
    }
    if (ADDITIONAL_KEYS.any { textValue(additional, it) }) {
      warnings << "Education and work preferences are saved, but they don't filter the results yet."
    }
    return warnings
  }

  /**
   * JSON null arrives as JSONObject.NULL (a truthy object whose toString() is
   * "null"), so a plain Groovy truth check isn't enough.
   */
  private static String cleanString(def value) {
    if (value == null) return null
    String text = value.toString().trim()
    (text && text != 'null') ? text : null
  }

  /** Null when blank, JSON null or "Doesn't Matter" (= don't filter on this field). */
  private static String textValue(Map source, String key) {
    String text = cleanString(source?.get(key))
    (text && text != DOESNT_MATTER) ? text : null
  }

  private static Integer parseAge(def raw, Integer fallback) {
    String text = cleanString(raw)
    if (!text) return fallback
    try {
      return new BigDecimal(text).intValue()
    } catch (NumberFormatException ignored) {
      log.warn "Invalid age parameter: ${raw}, using default: ${fallback}"
      return fallback
    }
  }
}
