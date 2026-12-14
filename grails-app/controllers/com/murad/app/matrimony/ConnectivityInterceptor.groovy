package com.murad.app.matrimony

/**
 * Renders views/error/noInternet.gsp when the server has no internet.
 *
 * Merge into your existing interceptor. ASSUMPTION: ConnectivityService exposes a boolean check;
 * rename isOnline() below to whatever your service method is actually called.
 */
class ConnectivityInterceptor {

  ConnectivityService connectivityService

  ConnectivityInterceptor() {
    // Everything except the endpoints below. Excluding these is what prevents:
    //  - the /error -> noInternet.gsp -> 500 -> /error recursion seen in your log
    //  - /connectivity/status returning the offline HTML page instead of JSON
    //  - static assets and websockets being blocked by the offline page
    matchAll()
      .excludes(controller: 'connectivity')
      .excludes(uri: '/connectivity/**')
      .excludes(uri: '/error')
      .excludes(uri: '/error/**')
      .excludes(uri: '/assets/**')
      .excludes(uri: '/ws/**')
      .excludes(uri: '/static/**')
  }

  boolean before() {
    if (connectivityService.isOnline()) {
      return true
    }

    response.status = 503
    render(view: '/error/noInternet', model: [returnUrl: safeReturnUrl()])
    return false
  }

  boolean after() { true }

  void afterView() {}

  /**
   * Only same-site relative paths are allowed; anything else becomes "/".
   * Sanitising here keeps the GSP <body> attribute simple (no quotes/?: inside ${}),
   * which is what broke GSP parsing before.
   */
  private String safeReturnUrl() {
    String uri = request.forwardURI ?: request.requestURI ?: '/'
    String qs = request.queryString
    String target = qs ? "${uri}?${qs}" : uri

    boolean ok = target.startsWith('/') &&
      !target.startsWith('//') &&
      !target.startsWith('/\\') &&
      !target.contains('\r') &&
      !target.contains('\n')

    return ok ? target : '/'
  }
}
