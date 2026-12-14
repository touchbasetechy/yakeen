package com.murad.app.matrimony.websocket

import java.security.Principal

/** STOMP principal; name = Person.id as a string. */
class ChatPrincipal implements Principal {
  final String name

  ChatPrincipal(String name) { this.name = name }
}
