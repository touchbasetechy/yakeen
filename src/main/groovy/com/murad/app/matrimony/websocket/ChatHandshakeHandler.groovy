package com.murad.app.matrimony.websocket

import org.springframework.http.server.ServerHttpRequest
import org.springframework.web.socket.WebSocketHandler
import org.springframework.web.socket.server.support.DefaultHandshakeHandler

import java.security.Principal

/** Turns the id captured at handshake into the STOMP session Principal. */
class ChatHandshakeHandler extends DefaultHandshakeHandler {

  @Override
  protected Principal determineUser(ServerHttpRequest request, WebSocketHandler wsHandler,
                                    Map<String, Object> attributes) {
    Long id = attributes[SessionAuthHandshakeInterceptor.USER_ATTR] as Long
    id != null ? new ChatPrincipal(id.toString()) : null
  }
}
