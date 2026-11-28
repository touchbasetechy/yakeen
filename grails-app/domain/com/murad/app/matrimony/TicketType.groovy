package com.murad.app.matrimony

import org.grails.datastore.gorm.GormEntity

class TicketType implements GormEntity<TicketType> {
  String code
  String name
  String description
  Integer displayOrder = 0

  static hasMany = [tickets: Ticket]
  static mapping = {
    table(name "ticket_type")
    version(versioned: false)

    tickets fetch: 'select', cascade: 'all'
  }

  static constraints = {
    tickets nullable: true
    description nullable: true
    code blank: false, unique: true
    displayOrder nullable: true
  }
}
