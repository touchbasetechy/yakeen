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

  /** People this user has exchanged messages with, most recent conversation first. */
  List<Map> recentPartners(Long me, int max = 30) {
    List<Long> lastIds = ChatMessage.executeQuery(
      '''select max(m.id) from ChatMessage m
         where m.senderId = :me or m.receiverId = :me
         group by m.roomId
         order by max(m.id) desc''',
      [me: me], [max: max]) as List<Long>
    if (!lastIds) return []

    List<Long> partnerIds = ChatMessage.findAllByIdInList(lastIds, [sort: 'id', order: 'desc'])
      .collect { it.senderId == me ? it.receiverId : it.senderId }
      .findAll { canChat(me, it) }
    if (!partnerIds) return []

    Map<Long, Person> people = Person.findAllByIdInList(partnerIds).collectEntries { [(it.id): it] }
    partnerIds.findResults { Long id ->
      Person p = people[id]
      p ? [id: id, firstName: p.firstName ?: '', lastName: p.lastName ?: ''] : null
    }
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

  /**
   * REST history shape. Carries the same attachment fields as the live STOMP event,
   * so chat.js renders restored and live messages identically.
   * Attachments for the whole page are loaded with one query.
   */
  List<Map> toMaps(List<ChatMessage> rows) {
    List<Long> ids = rows.findResults { it.attachmentId }.unique()
    Map<Long, ChatAttachment> attachments = ids ?
      ChatAttachment.findAllByIdInList(ids).collectEntries { [(it.id): it] } : [:]

    rows.collect { ChatMessage m ->
      toMap(m, m.attachmentId ? attachments[m.attachmentId] : null)
    }
  }

  /** Single row; `att` is ignored unless it belongs to the same room as the message. */
  Map toMap(ChatMessage m, ChatAttachment att) {
    Map map = [id       : m.id, sender: m.senderId.toString(), roomId: m.roomId,
               content  : m.content ?: '', messageType: m.messageType,
               timestamp: m.dateCreated.toInstant().toString(), eventType: 'MESSAGE']

    if (att && att.roomId == m.roomId) {
      map.attachmentId = att.id
      map.attachmentName = att.originalName
      map.attachmentType = att.contentType
      map.attachmentSize = att.sizeBytes
    }
    map
  }
}
