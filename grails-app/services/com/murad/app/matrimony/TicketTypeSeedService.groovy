package com.murad.app.matrimony

import grails.gorm.transactions.Transactional
import groovy.json.JsonSlurper

/**
 * Loads seed/ticket_types.json from the classpath into the ticket_type table.
 * Idempotent: safe to run on every startup.
 *
 * Each entry needs "name" and "description". An optional "code" pins the stable
 * key; if absent, the code is derived from the name (e.g. "Payment Failure"
 * becomes "payment_failure"). The "active" flag is never overwritten, so
 * types disabled by an admin stay disabled.
 * Note: no @Slf4j here - Grails injects `log` into services automatically.
 */
@Transactional
class TicketTypeSeedService {

  static final String SEED_FILE = 'seed/ticket_types.json'

  Map seed() {
    def stream = Thread.currentThread().contextClassLoader.getResourceAsStream(SEED_FILE)
    if (!stream) {
      log.error("Seed file not found on classpath: ${SEED_FILE}")
      return [ticketTypes: 0, updated: 0]
    }

    def json = stream.withCloseable { new JsonSlurper().parse(it, 'UTF-8') }
    List entries = (json instanceof List ? json : json.ticketTypes) as List

    int newTicketTypes = 0
    int updatedTicketTypes = 0

    entries.eachWithIndex { entry, int idx ->
      String name = entry.name as String
      String code = (entry.code ?: slugify(name)) as String
      String description = entry.description as String

      TicketType ticketType = TicketType.findByCode(code)
      if (!ticketType) {
        new TicketType(
          code: code,
          name: name,
          description: description,
          displayOrder: idx
        ).save(failOnError: true)
        newTicketTypes++
      } else if (ticketType.name != name ||
        ticketType.description != description ||
        ticketType.displayOrder != idx) {
        ticketType.name = name
        ticketType.description = description
        ticketType.displayOrder = idx
        ticketType.save(failOnError: true)
        updatedTicketTypes++
      }
    }

    log.info("Ticket type seed complete: ${newTicketTypes} new, ${updatedTicketTypes} updated " +
      "(total ${TicketType.count()} ticket types)")
    [ticketTypes: newTicketTypes, updated: updatedTicketTypes]
  }

  private static String slugify(String name) {
    name.toLowerCase()
      .replaceAll(/[^a-z0-9]+/, '_')
      .replaceAll(/^_+|_+$/, '')
      .take(80)
  }
}
