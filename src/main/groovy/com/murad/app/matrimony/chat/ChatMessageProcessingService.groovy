package com.murad.app.matrimony.chat

import com.murad.app.matrimony.ChatAttachment
import com.murad.app.matrimony.ChatMessage
import com.murad.app.matrimony.ChatService
import com.murad.app.matrimony.websocket.ChatEvent
import com.murad.app.matrimony.websocket.ChatRooms
import groovy.util.logging.Slf4j
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.messaging.simp.SimpMessagingTemplate
import org.springframework.stereotype.Service

/**
 * REPLACEMENT DRAFT. I had not seen the original ChatMessageProcessingService, so merge
 * this with yours (keep any extra logic such as unread counters).
 *
 * Persists a chat message (optionally with an attachment), broadcasts it to the room and
 * sends a notification to the receiver's /user/queue/chat.notify (the queue chat.js
 * re-dispatches as the "chat:notify" document event, which a chat button / badge can use).
 * Called by ChatMessageConsumer (RabbitMQ) and by ChatMessagePublisherService (fallback).
 */
@Slf4j
@Service
class ChatMessageProcessingService {

  @Autowired
  SimpMessagingTemplate brokerTemplate
  @Autowired
  ChatService chatService

  void process(Map m) {
    String uuid = m.messageUuid as String
    String roomId = m.roomId as String
    Long senderId = m.senderId as Long
    Long attachmentId = m.attachmentId as Long
    String content = ((m.content ?: '') as String).trim()

    // Save inside a transaction and return plain data, so the broadcast below can only
    // happen after the commit. Returns null when nothing should be broadcast.
    Map saved = ChatMessage.withTransaction { status ->
      // Idempotency: a Rabbit redelivery must not insert the message twice
      if (ChatMessage.findByMessageUuid(uuid)) {
        log.info("Duplicate chat message {} ignored", uuid)
        return null
      }

      ChatAttachment att = null
      if (attachmentId) {
        att = ChatAttachment.get(attachmentId)
        // The attachment must exist, belong to the sender and belong to this room
        if (!att || att.uploaderId != senderId || att.roomId != roomId) {
          log.warn("Rejected attachment {} from user {} for room {}", attachmentId, senderId, roomId)
          return null
        }
      }

      if (!content && !att) return null

      String type = att ? (att.contentType?.startsWith('image/') ? 'IMAGE' : 'FILE') : 'TEXT'

      ChatMessage msg = new ChatMessage(
        messageUuid: uuid,
        roomId: roomId,
        senderId: senderId,
        receiverId: ChatRooms.otherParticipant(roomId, senderId),
        content: content,
        messageType: type,
        attachmentId: att?.id
      )
      msg.save(failOnError: true, flush: true)

      return [
        id            : msg.id,
        roomId        : msg.roomId,
        senderId      : msg.senderId,
        receiverId    : msg.receiverId,
        content       : msg.content,
        messageType   : msg.messageType,
        timestamp     : msg.dateCreated.toInstant().toString(),
        attachmentId  : att?.id,
        attachmentName: att?.originalName,
        attachmentType: att?.contentType,
        attachmentSize: att?.sizeBytes
      ]
    } as Map

    if (saved == null) return

    String senderName = chatService.displayName(saved.senderId as Long)

    brokerTemplate.convertAndSend("/topic/chat.${saved.roomId}".toString(), new ChatEvent(
      id: saved.id as Long,
      sender: saved.senderId.toString(),
      senderDisplayName: senderName,
      roomId: saved.roomId as String,
      content: saved.content as String,
      messageType: saved.messageType as String,
      timestamp: saved.timestamp as String,
      eventType: 'MESSAGE',
      attachmentId: saved.attachmentId as Long,
      attachmentName: saved.attachmentName as String,
      attachmentType: saved.attachmentType as String,
      attachmentSize: saved.attachmentSize as Long
    ))

    notifyReceiver(saved, senderName)
  }

  /**
   * Tells the receiver a message arrived, so a chat button / badge can update even when the
   * chat panel for this room is closed. An attachment-only message has no text, so a short
   * preview is built for it.
   */
  private void notifyReceiver(Map saved, String senderName) {
    try {
      String preview = saved.content as String
      if (!preview) {
        preview = saved.attachmentId ?
          (saved.messageType == 'IMAGE' ? 'Sent a photo' : "Sent a file: ${saved.attachmentName}".toString()) :
          ''
      }

      brokerTemplate.convertAndSendToUser(saved.receiverId.toString(), '/queue/chat.notify', [
        type             : 'MESSAGE',
        eventType        : 'MESSAGE',
        messageId        : saved.id,
        roomId           : saved.roomId,
        sender           : saved.senderId.toString(),
        senderId         : saved.senderId,
        senderDisplayName: senderName,
        content          : preview,
        messageType      : saved.messageType,
        hasAttachment    : saved.attachmentId != null,
        attachmentName   : saved.attachmentName,
        timestamp        : saved.timestamp
      ])
    } catch (Exception e) {
      // a failed notification must never undo or hide a saved message
      log.warn("Could not notify user {} about message {}: {}", saved.receiverId, saved.id, e.message)
    }
  }
}
