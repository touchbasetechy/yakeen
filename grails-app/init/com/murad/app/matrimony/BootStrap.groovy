package com.murad.app.matrimony


import groovy.util.logging.Slf4j

@Slf4j
class BootStrap {
  def geoLocationService
  def religionService
  def countryCodeService
  def hobbySeedService
  def ticketTypeSeedService
  def personSeederService

  def init = { servletContext ->
    // Fail fast: if a data file is missing/invalid, the app refuses to start
    // instead of failing on the first user request.
    religionService.loadReligionsWithCaste()
    countryCodeService.loadCountryCodes()
    countryCodeService.loadWorldCurrencies()
    // hobbySeedService.seed()
    ticketTypeSeedService.seed()
//    if (Environment.current == Environment.DEVELOPMENT) {
//    Map result = personSeederService.seed()
//    log.info("PersonSeeder result: created=${result.created}, skipped=${result.skipped}, failed=${result.failed.size()}")
//    if (result.failed) {
//      throw new IllegalStateException("Person seeding failed for ${result.failed.size()} row(s): ${result.failed}")
//    }
//    }
  }

  def destroy = {
    geoLocationService.shutdown()
  }
}
