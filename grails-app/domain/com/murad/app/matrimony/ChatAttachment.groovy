package com.murad.app.matrimony

class ChatAttachment {

  String roomId          // chat room key, e.g. "118_215" (same value /chat/open returns)
  Long uploaderId        // person id of the uploader
  String originalName    // sanitised display name shown to users
  String contentType     // decided by the server from the extension, never from the client
  Long sizeBytes
  String storedName      // random name on disk (UUID + extension)
  Date dateCreated

  static constraints = {
    roomId maxSize: 64
    originalName maxSize: 150
    contentType maxSize: 120
    storedName maxSize: 80, unique: true
  }

  static mapping = {
    table 'chat_attachment'
    roomId index: 'chat_attachment_room_idx'
  }
}
