package com.murad.app.matrimony

import org.grails.datastore.gorm.GormEntity

import java.time.LocalDateTime

class PersonDetails implements GormEntity<PersonDetails> {
  LocalDateTime dob
  BigDecimal age
  String gender
  String religion
  String caste
  String smokingHabit
  String drinkingHabit
  static belongsTo = [person: Person]

  static mapping = {
    table name: "person_details"   // fixed: was table(name "person_details")
    version false
  }

  // Grails properties are NOT nullable by default; the seeder may pass nulls
  static constraints = {
    dob nullable: true
    age nullable: true
    gender nullable: true, blank: true
    religion nullable: true, blank: true
    caste nullable: true, blank: true
    smokingHabit nullable: true, blank: true
    drinkingHabit nullable: true, blank: true
  }
}
