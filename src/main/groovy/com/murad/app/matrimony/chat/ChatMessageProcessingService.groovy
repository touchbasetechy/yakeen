package com.murad.app.matrimony.chat

import com.murad.app.matrimony.ChatMessage
import com.murad.app.matrimony.ChatService
import com.murad.app.matrimony.websocket.ChatEvent
import com.murad.app.matrimony.websocket.ChatRooms
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.messaging.simp.SimpMessagingTemplate
import org.springframework.stereotype.Service

/**
 * Validate + persist + broadcast a chat message.
 * Used by ChatMessageConsumer (normal path) and ChatMessagePublisherService (fallback).
 * Throws raw exceptions; retry/DLQ translation stays in the consumer.
 */
@Service
class ChatMessageProcessingService {

  @Autowired
  ChatService chatService
  @Autowired
  SimpMessagingTemplate brokerTemplate

  void process(Map payload) {
    String roomId = payload.roomId as String
    Long senderId = payload.senderId as Long

    if (!ChatRooms.isParticipant(roomId, senderId)) {
      throw new IllegalArgumentException("Sender ${senderId} is not in room ${roomId}")
    }

    ChatMessage saved = chatService.saveMessage(payload.messageUuid as String, roomId, senderId, payload.content as String)
    ChatEvent event = chatService.toEvent(saved)

    brokerTemplate.convertAndSend("/topic/chat.${roomId}".toString(), event)
    brokerTemplate.convertAndSendToUser(saved.receiverId.toString(), '/queue/chat.notify', event)
  }
}
