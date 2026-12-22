package com.murad.app.matrimony

import com.murad.app.matrimony.chat.ChatMessagePublisherService
import com.murad.app.matrimony.websocket.ChatEvent
import com.murad.app.matrimony.websocket.ChatPayload
import com.murad.app.matrimony.websocket.ChatRooms
import groovy.util.logging.Slf4j
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.messaging.handler.annotation.MessageMapping
import org.springframework.messaging.handler.annotation.Payload
import org.springframework.messaging.simp.SimpMessagingTemplate
import org.springframework.stereotype.Controller

import java.security.Principal
import java.time.Instant

/**
 * STOMP controller. Keep it in src/main/groovy (NOT grails-app/controllers) so Grails
 * does not treat it as a web controller subject to @Secured / rejectIfNoRule.
 *
 * Client publishes to /app/chat.{send|join|leave|typing|stopTyping},
 * subscribes to /topic/chat.{roomId} and /user/queue/chat.notify.
 *
 * The sender is ALWAYS taken from the authenticated Principal, never from the payload.
 * Messages go through RabbitMQ (durable, retried, DLQ) and are persisted + broadcast by
 * ChatMessageConsumer. Ephemeral events (typing/presence) are broadcast directly.
 */
@Controller
@Slf4j
class ChatWebSocketController {

  @Autowired
  ChatService chatService
  @Autowired
  ChatMessagePublisherService publisher
  @Autowired
  SimpMessagingTemplate brokerTemplate

  @MessageMapping('/chat.send')
  void sendMessage(@Payload ChatPayload payload, Principal principal) {
    Long me = principal?.name as Long
    if (!allowed(payload?.roomId, me)) return

    String content = payload.content?.trim() ?: ''
    Long attachmentId = payload.attachmentId

    // A message needs text, an attachment, or both
    if (!content && !attachmentId) return
    if (content.length() > ChatService.MAX_LENGTH) content = content.substring(0, ChatService.MAX_LENGTH)

    publisher.publish([
      messageUuid : UUID.randomUUID().toString(),
      roomId      : payload.roomId,
      senderId    : me,
      content     : content,
      attachmentId: attachmentId
    ])
  }

  @MessageMapping('/chat.join')
  void joinRoom(@Payload ChatPayload payload, Principal principal) {
    presence(payload, principal, 'JOIN')
  }

  @MessageMapping('/chat.leave')
  void leaveRoom(@Payload ChatPayload payload, Principal principal) {
    presence(payload, principal, 'LEAVE')
  }

  @MessageMapping('/chat.typing')
  void typing(@Payload ChatPayload payload, Principal principal) {
    ephemeral(payload, principal, 'TYPING')
  }

  @MessageMapping('/chat.stopTyping')
  void stopTyping(@Payload ChatPayload payload, Principal principal) {
    ephemeral(payload, principal, 'STOP_TYPING')
  }

  // ── helpers ─────────────────────────────────────────────────────

  private void presence(ChatPayload payload, Principal principal, String type) {
    Long me = principal?.name as Long
    if (!allowed(payload?.roomId, me)) return
    String name = chatService.displayName(me)
    brokerTemplate.convertAndSend(topic(payload.roomId),
      ChatEvent.presence(me.toString(), name, payload.roomId, type, Instant.now().toString()))
  }

  private void ephemeral(ChatPayload payload, Principal principal, String type) {
    Long me = principal?.name as Long
    if (!allowed(payload?.roomId, me)) return
    brokerTemplate.convertAndSend(topic(payload.roomId), new ChatEvent(
      sender: me.toString(), roomId: payload.roomId, content: '',
      messageType: 'SYSTEM', eventType: type, timestamp: Instant.now().toString()))
  }

  private boolean allowed(String roomId, Long me) {
    if (!ChatRooms.isParticipant(roomId, me)) {
      log.warn("Rejected chat frame: user={} room={}", me, roomId)
      return false
    }
    chatService.canChat(me, ChatRooms.otherParticipant(roomId, me))
  }

  private static String topic(String roomId) { "/topic/chat.${roomId}".toString() }
}
