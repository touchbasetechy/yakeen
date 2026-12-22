package com.murad.app.matrimony

class ChatMessage {

  String messageUuid        // idempotency key: a Rabbit retry must not insert twice
  String roomId
  Long senderId
  Long receiverId
  String content
  String messageType = 'TEXT'
  Long attachmentId         // ChatAttachment.id, null for plain text messages
  Date dateCreated

  static constraints = {
    messageUuid blank: false, unique: true, maxSize: 36
    roomId blank: false, maxSize: 40
    senderId nullable: false
    receiverId nullable: false
    content blank: true, nullable: true, maxSize: 2000   // an image may be sent without a caption
    messageType inList: ['TEXT', 'SYSTEM', 'IMAGE', 'FILE']
    attachmentId nullable: true
  }

  static mapping = {
    table 'chat_message'
    roomId index: 'chat_message_room_idx'
    attachmentId index: 'chat_message_attachment_idx'
  }
}
