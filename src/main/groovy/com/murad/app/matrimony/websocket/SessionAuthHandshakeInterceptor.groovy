package com.murad.app.matrimony.websocket

import com.murad.app.matrimony.Person
import grails.plugin.springsecurity.userdetails.GrailsUser
import org.springframework.http.HttpStatus
import org.springframework.http.server.ServerHttpRequest
import org.springframework.http.server.ServerHttpResponse
import org.springframework.http.server.ServletServerHttpRequest
import org.springframework.security.authentication.AnonymousAuthenticationToken
import org.springframework.security.core.Authentication
import org.springframework.security.core.context.SecurityContext
import org.springframework.security.web.context.HttpSessionSecurityContextRepository
import org.springframework.web.socket.WebSocketHandler
import org.springframework.web.socket.server.HandshakeInterceptor

/**
 * /ws/** bypasses the Spring Security filter chain, so we authenticate the handshake
 * ourselves from the logged-in HTTP session and stash the user id for the handshake handler.
 */
class SessionAuthHandshakeInterceptor implements HandshakeInterceptor {

  static final String USER_ATTR = 'chatUserId'

  @Override
  boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response,
                          WebSocketHandler wsHandler, Map<String, Object> attributes) {
    println ">>> chat handshake: ${request.URI}"
    if (!(request instanceof ServletServerHttpRequest)) return false

    def session = ((ServletServerHttpRequest) request).servletRequest.getSession(false)
    Object ctx = session?.getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY)
    Authentication auth = (ctx instanceof SecurityContext) ? ((SecurityContext) ctx).authentication : null

    println ">>> chat handshake: session=${session?.id != null} auth=${auth?.class?.simpleName} principal=${auth?.principal?.class?.simpleName}"
    if (auth == null || !auth.authenticated || auth instanceof AnonymousAuthenticationToken) {
      println '>>> chat handshake REJECTED: not authenticated'
      response.setStatusCode(HttpStatus.UNAUTHORIZED)
      return false
    }

    Long userId = resolveUserId(auth)
    if (userId == null) {
      response.setStatusCode(HttpStatus.UNAUTHORIZED)
      return false
    }
    attributes[USER_ATTR] = userId
    println ">>> chat handshake OK userId=${userId}"
    true
  }

  @Override
  void afterHandshake(ServerHttpRequest request, ServerHttpResponse response,
                      WebSocketHandler wsHandler, Exception exception) {}

  private static Long resolveUserId(Authentication auth) {
    Object principal = auth.principal
    // Person implements UserDetails, so it is usually the principal itself
    if (principal instanceof Person) return ((Person) principal).id as Long
    if (principal instanceof GrailsUser) return ((GrailsUser) principal).id as Long
    // OAuth2 / string principals: resolve by username (Person.eMail)
    String username = auth.name
    Person.withNewSession { Person.findByEMail(username)?.id as Long }
  }
}
