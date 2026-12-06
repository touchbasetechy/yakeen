package com.murad.app.matrimony

import grails.gorm.transactions.Transactional
import grails.plugin.springsecurity.annotation.Secured

@Secured(['ROLE_USER'])
class SpouseprofileController {

  private static final String NA = 'Not Available'

  @Transactional(readOnly = true)
  def readSpouseProfile() {
    Long personId = params.long('id')
    Person person = personId ? Person.get(personId) : null
    if (!person) {
      response.sendError(404)
      return
    }

    // ---- Person ----
    PersonDetails personalDetails = person.personDetails

    List<Map> personalData = [[
                                Name         : "${person.firstName ?: ''} ${person.lastName ?: ''}".trim(),
                                EMail        : person.eMail ?: '',
                                Age          : pair(wholeNumber(personalDetails?.age), personalDetails?.gender, 'Age', 'Gender', ' - '),
                                Religion     : pair(personalDetails?.religion, bracketed(personalDetails?.caste), 'Religion', 'Caste', ' - '),
                                SmokingHabit : orNA(personalDetails?.smokingHabit),
                                DrinkingHabit: orNA(personalDetails?.drinkingHabit)
                              ]]

    // ---- Own family ----
    FamilyDetails familyDetails = person.familyDetails

    List<Map> familyData = [[
                              MaritalStatus: orNA(familyDetails?.maritalStatus),
                              Children     : orNA([familyDetails?.children, familyDetails?.childrenStatus].findAll { it }.join(' - ')),
                              FamilyStatus : orNA(familyDetails?.familyStatus),
                              FamilyType   : orNA(familyDetails?.familyType),
                              FamilyValues : orNA(familyDetails?.familyValues),
                              Disabilities : orNA(familyDetails?.disabilities),
                              Height       : orNA(familyDetails?.height),
                              Weight       : orNA(familyDetails?.weight)
                            ]]

    // ---- Contact details (one map per row) ----
    List<Map> contactData = person.contactDetails.collect { ContactDetails c ->
      [
        Country: orNA(c.country),
        Flag   : c.flag ?: '',
        Mobile : orNA([c.isdCode, c.mobileNumber].findAll { it }.join(' ')),
        EMail  : orNA(c.eMail),
        Primary: yesNo(c.isPrimary)
      ]
    }

    // ---- Education details ----
    List<Map> educationData = person.educationDetails.collect { EducationDetails e ->
      [
        Name               : orNA(e.name),
        Institution        : orNA(e.institution),
        InstitutionLocation: orNA(e.institutionLocation),
        University         : orNA(e.university),
        UniversityLocation : orNA(e.universityLocation),
        Highest            : yesNo(e.isHighest)
      ]
    }

    // ---- Profession details ----
    List<Map> professionData = person.professionDetails.collect { ProfessionalDetails p ->
      [
        Designation : orNA(p.designation),
        Organisation: orNA(p.organisation),
        Location    : orNA(p.organisationLocation),
        Category    : orNA(p.jobCategory),
        Current     : yesNo(p.isCurrent),
        Country     : orNA(p.country),
        Salary      : p.salary ? [p.denomination ?: p.currencyCode, p.salary, p.salaryFor].findAll { it }.join(' ') : NA
      ]
    }

    // ---- Addresses ----
    List<Map> addressData = person.address.collect { Address a ->
      [
        Type      : (a.addressType == 'Other' && a.otherType) ? a.otherType : orNA(a.addressType),
        Street    : orNA([a.street1, a.street2].findAll { it }.join(', ')),
        City      : orNA(a.city),
        District  : orNA(a.district),
        State     : orNA(a.state),
        Country   : orNA(a.country),
        PostalCode: orNA(a.postalCode)
      ]
    }

    // ---- Hobbies ----
    List<Map> hobbyData = person.hobbies.collect { Hobby h -> h.name?.toString()?.trim() }.findAll { it }.sort().collect { String name -> [Hobby: name] }

    render(view: 'readSpouseProfile', model: [
      personalData  : personalData,
      familyData    : familyData,
      contactData   : contactData,
      educationData : educationData,
      professionData: professionData,
      addressData   : addressData,
      hobbyData     : hobbyData
    ])
  }

  // ------------------------------------------------------------------ helpers

  private static String orNA(Object value) {
    String text = value?.toString()?.trim()
    text ? text : NA
  }

  private static String yesNo(Boolean value) {
    value == null ? NA : (value ? 'Yes' : 'No')
  }

  private static Integer wholeNumber(Object value) {
    value instanceof Number ? ((Number) value).intValue() : null
  }

  private static String bracketed(Object value) {
    value ? "[ ${value} ]".toString() : null
  }

  /** "a - b" when both exist, otherwise "A - Not Available, B - Not Available" for whichever is missing. */
  private static String pair(Object first, Object second, String firstLabel, String secondLabel, String separator) {
    String a = first ? first.toString() : null
    String b = second ? second.toString() : null
    if (a && b) {
      return "${a}${separator}${b}".toString()
    }
    [a ?: "${firstLabel} - ${NA}", b ?: "${secondLabel} - ${NA}"].join(', ')
  }
}
