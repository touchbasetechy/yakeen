package com.murad.app.matrimony

import com.murad.app.matrimony.websocket.ChatEvent
import com.murad.app.matrimony.websocket.ChatRooms
import grails.gorm.transactions.Transactional

@Transactional
class ChatService {

  static final int MAX_LENGTH = 2000

  /** Hook for business rules (mutual interest, blocked users, premium only...). */
  boolean canChat(Long userA, Long userB) {
    userA != null && userB != null && userA != userB
  }

  /** Idempotent: a redelivered message returns the row saved the first time. */
  ChatMessage saveMessage(String messageUuid, String roomId, Long senderId, String content) {
    ChatMessage existing = ChatMessage.findByMessageUuid(messageUuid)
    if (existing) return existing

    Long receiverId = ChatRooms.otherParticipant(roomId, senderId)
    new ChatMessage(
      messageUuid: messageUuid,
      roomId: roomId,
      senderId: senderId,
      receiverId: receiverId,
      content: content,
      messageType: 'TEXT'
    ).save(failOnError: true, flush: true)
  }

  /** Oldest-first page of history; pass `before` (a message id) to page backwards. */
  List<ChatMessage> history(String roomId, Long before = null, int max = 50) {
    int limit = Math.max(1, Math.min(max, 100))
    List<ChatMessage> rows = ChatMessage.withCriteria {
      eq('roomId', roomId)
      if (before) lt('id', before)
      order('id', 'desc')
      maxResults(limit)
    } as List<ChatMessage>
    rows.reverse()
  }

  String displayName(Long personId) {
    Person p = personId ? Person.get(personId) : null
    p ? "${p.firstName} ${p.lastName}".trim() : 'Member'
  }

  /** STOMP broadcast shape (matches ChatEvent). sender = Person id as string. */
  ChatEvent toEvent(ChatMessage m) {
    new ChatEvent(
      id: m.id,
      sender: m.senderId.toString(),
      senderDisplayName: displayName(m.senderId),
      roomId: m.roomId,
      content: m.content,
      messageType: m.messageType,
      timestamp: m.dateCreated.toInstant().toString(),
      eventType: 'MESSAGE'
    )
  }

  /** Lightweight shape for the REST history endpoint (no per-row name lookup). */
  Map toMap(ChatMessage m) {
    [id         : m.id, sender: m.senderId.toString(), roomId: m.roomId, content: m.content,
     messageType: m.messageType, timestamp: m.dateCreated.toInstant().toString(), eventType: 'MESSAGE']
  }
}
