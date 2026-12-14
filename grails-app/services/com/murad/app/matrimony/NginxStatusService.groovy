// grails-app/services/com/murad/app/matrimony/NginxStatusService.groovy
package com.murad.app.matrimony


import groovy.transform.CompileStatic

@CompileStatic
class NginxStatusService {

  /** TCP check: is anything listening on the nginx port? */
  boolean isPortOpen(String host = 'localhost', int port = 8080, int timeoutMs = 1000) {
    try {
      new Socket().withCloseable { Socket s ->
        s.connect(new InetSocketAddress(host, port), timeoutMs)
        return true
      }
    } catch (IOException ignored) {
      return false
    }
  }

  /** HTTP check: does nginx respond, and does it identify itself as nginx? */
  Map httpCheck(String url = 'http://localhost:8080/', int timeoutMs = 2000) {
    try {
      HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection()
      c.connectTimeout = timeoutMs
      c.readTimeout = timeoutMs
      c.requestMethod = 'HEAD'
      int code = c.responseCode
      String server = c.getHeaderField('Server') ?: ''
      return [up     : true, status: code, server: server,
              isNginx: server.toLowerCase().contains('nginx')]
    } catch (IOException e) {
      return [up: false, error: e.message]
    }
  }
}
