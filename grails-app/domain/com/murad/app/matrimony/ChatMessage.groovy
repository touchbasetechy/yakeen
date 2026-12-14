package com.murad.app.matrimony

class ChatMessage {

  String messageUuid        // idempotency key: a Rabbit retry must not insert twice
  String roomId
  Long senderId
  Long receiverId
  String content
  String messageType = 'TEXT'
  Date dateCreated

  static constraints = {
    messageUuid blank: false, unique: true, maxSize: 36
    roomId blank: false, maxSize: 40
    senderId nullable: false
    receiverId nullable: false
    content blank: false, maxSize: 2000
    messageType inList: ['TEXT', 'SYSTEM']
  }

  static mapping = {
    table 'chat_message'
    version false
    roomId index: 'chat_message_room_idx'
  }
}
