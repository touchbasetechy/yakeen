package com.murad.app.matrimony

import grails.converters.JSON

/**
 * JSON endpoint polled by views/error/noInternet.gsp.
 *
 * It MUST use exactly the same check as ConnectivityInterceptor, and it must never be cached.
 * ASSUMPTION: ConnectivityService has isOnline(); rename it to match your interceptor's call.
 * If your service caches its last result, make sure isOnline() here performs a fresh probe.
 */
class ConnectivityController {

  static allowedMethods = [status: 'GET']

  ConnectivityService connectivityService
  RabbitHealthService rabbitHealthService

  def status() {
    response.setHeader('Cache-Control', 'no-store, no-cache, must-revalidate, max-age=0')
    response.setHeader('Pragma', 'no-cache')
    response.setDateHeader('Expires', 0)

    boolean online = false
    String detail = null
    try {
      online = connectivityService.isOnline()
      if (!online) {
        detail = 'server probe failed'
      }
    } catch (Throwable t) {
      online = false          // any error means "not online" - never default to true
      detail = t.class.simpleName
    }

    render([online: online, detail: detail, checkedAt: System.currentTimeMillis()] as JSON)
  }

  def rabbit() {
    def s = rabbitHealthService.status()
    response.status = s.amqpOk ? 200 : 503
    render s as JSON
  }
}
