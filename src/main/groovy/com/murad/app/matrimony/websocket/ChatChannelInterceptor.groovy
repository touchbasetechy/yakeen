package com.murad.app.matrimony.websocket

import org.springframework.messaging.Message
import org.springframework.messaging.MessageChannel
import org.springframework.messaging.MessageDeliveryException
import org.springframework.messaging.simp.stomp.StompCommand
import org.springframework.messaging.simp.stomp.StompHeaderAccessor
import org.springframework.messaging.support.ChannelInterceptor
import org.springframework.messaging.support.MessageHeaderAccessor

/**
 * Authorises STOMP frames. Without this, any logged-in user could SUBSCRIBE to
 * /topic/chat.<anyRoom> and read other people's conversations.
 *
 * The user id captured by SessionAuthHandshakeInterceptor is stored in the STOMP session
 * attributes for EVERY SockJS transport. Only the native WebSocket transport also gets a
 * Principal from ChatHandshakeHandler; the XHR fallbacks use the (anonymous) servlet
 * principal. So on CONNECT we promote the session attribute to the STOMP user.
 */
class ChatChannelInterceptor implements ChannelInterceptor {

  static final String ROOM_TOPIC = '/topic/chat.'

  @Override
  Message<?> preSend(Message<?> message, MessageChannel channel) {
    StompHeaderAccessor acc = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor)
    if (acc == null || acc.command == null) return message

    println ">>> chat stomp ${acc.command} dest=${acc.destination} user=${acc.user?.name} sessionUser=${sessionUserId(acc)}"
    switch (acc.command) {
      case StompCommand.CONNECT:
        if (acc.user == null) {
          Long id = sessionUserId(acc)
          if (id == null) throw new MessageDeliveryException('Unauthenticated')
          acc.setUser(new ChatPrincipal(id.toString()))
        }
        break

      case StompCommand.SUBSCRIBE:
        String dest = acc.destination
        Long uid = (acc.user?.name as Long) ?: sessionUserId(acc)
        if (dest?.startsWith(ROOM_TOPIC)) {
          if (!ChatRooms.isParticipant(dest.substring(ROOM_TOPIC.length()), uid)) {
            throw new MessageDeliveryException('Not a participant of this room')
          }
        } else if (!(dest?.startsWith('/user/'))) {
          throw new MessageDeliveryException('Destination not allowed')
        }
        break
    }
    message
  }

  private static Long sessionUserId(StompHeaderAccessor acc) {
    Object v = acc.sessionAttributes?.get(SessionAuthHandshakeInterceptor.USER_ATTR)
    v != null ? (v as Long) : null
  }
}
