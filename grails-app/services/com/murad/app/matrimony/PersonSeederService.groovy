package com.murad.app.matrimony

import groovy.json.JsonSlurper
import groovy.util.logging.Slf4j

import java.time.LocalDateTime

/**
 * Seeds Person + PersonDetails from src/main/resources/seed/person_sample_data.json.
 *
 * Idempotent: a person whose e-mail already exists is skipped.
 * Each row runs in its own transaction, so one bad row rolls back only itself.
 * Passwords are plaintext in the JSON on purpose: Person.beforeInsert encodes them.
 */
@Slf4j
class PersonSeederService {

  static final String SEED_RESOURCE = '/seed/person_sample_data.json'
  static final String DEFAULT_AUTHORITY = 'ROLE_USER'

  // eMail is deliberately NOT here: it is assigned explicitly in createPerson
  // because map-constructor binding of "eMail" (getter getEMail) is unreliable.
  private static final List<String> PERSON_FIELDS = [
    'firstName', 'lastName', 'mobileNumber', 'password',
    'enabled', 'accountExpired', 'accountLocked', 'passwordExpired',
    'githubId', 'githubUsername', 'profilePicture'
  ]

  Map seed(String resource = SEED_RESOURCE) {
    List<Map> rows = loadRows(resource)
    log.info("Person seeding: ${rows.size()} rows read from ${resource}")
    ensureDefaultPersonType()

    int created = 0
    int skipped = 0
    List<String> failed = []

    rows.each { Map row ->
      String email = row.eMail as String
      try {
        boolean made = Person.withNewTransaction { createPerson(row) }
        if (made) {
          created++
        } else {
          skipped++
        }
      } catch (Exception e) {
        log.error("Could not seed person ${email}: ${e.message}", e)
        failed << "${email}: ${e.message}".toString()
      }
    }

    log.info("Person seeding finished: ${created} created, ${skipped} skipped, ${failed.size()} failed")
    return [created: created, skipped: skipped, failed: failed]
  }

  private boolean createPerson(Map row) {
    String email = row.eMail as String
    // findWhere avoids the findByEMail property-name resolution quirk for "eMail"
    Person existing = Person.findWhere(eMail: email)
    if (existing) {
      log.error("User already exists!!",)
      return false
    }

    Person person = new Person(row.subMap(PERSON_FIELDS))
    person.eMail = email

    Map d = row.personDetails as Map
    if (d) {
      PersonDetails details = new PersonDetails(
        dob: d.dob ? LocalDateTime.parse(d.dob as String) : null,
        age: d.age != null ? new BigDecimal(d.age.toString()) : null,
        gender: d.gender,
        religion: d.religion,
        caste: d.caste,
        smokingHabit: d.smokingHabit,
        drinkingHabit: d.drinkingHabit
      )
      details.person = person
      person.personDetails = details
    }

    // PersonType's persistent property is personTypeName (column "authority")
    PersonType type = PersonType.findByPersonTypeName(DEFAULT_AUTHORITY)
    if (type) {
      person.addToPersonTypes(type)
    }

    try {
      if (!person.validate()) {
        log.error("User validation failed")
        return false
      }
      def savedPerson = person.save(flush: true, failOnError: true)
      if (savedPerson) {
        log.info("User saved!!")
        return true
      } else {
        log.info("Attempt to save user failed!!")
        return false
      }
    } catch (Exception e) {
      log.error("failed saving person: ", e)
      return false
    }
  }

  private void ensureDefaultPersonType() {
    PersonType.withNewTransaction {
      if (!PersonType.findByPersonTypeName(DEFAULT_AUTHORITY)) {
        new PersonType(personTypeName: DEFAULT_AUTHORITY).save(flush: true, failOnError: true)
      }
    }
  }

  private List<Map> loadRows(String resource) {
    InputStream stream = PersonSeederService.class.getResourceAsStream(resource)
    if (!stream) {
      throw new FileNotFoundException("Seed file not found on classpath: ${resource}")
    }
    return new InputStreamReader(stream, 'UTF-8').withCloseable { Reader reader ->
      new JsonSlurper().parse(reader) as List<Map>
    }
  }
}
