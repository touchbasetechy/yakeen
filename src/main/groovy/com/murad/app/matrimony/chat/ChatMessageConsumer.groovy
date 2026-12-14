package com.murad.app.matrimony.chat

import com.murad.app.matrimony.ChatMessage
import com.murad.app.matrimony.ChatService
import com.murad.app.matrimony.config.RabbitConfig
import com.murad.app.matrimony.websocket.ChatEvent
import com.murad.app.matrimony.websocket.ChatRooms
import groovy.util.logging.Slf4j
import org.springframework.amqp.rabbit.annotation.RabbitListener
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.dao.DataAccessResourceFailureException
import org.springframework.dao.TransientDataAccessException
import org.springframework.messaging.simp.SimpMessagingTemplate
import org.springframework.stereotype.Component

/**
 * Container uses AcknowledgeMode.AUTO (see RabbitConfig patch): returning normally = ack,
 * throwing = the retry interceptor decides. TransientChatException is retried with
 * backoff; any other exception is dead-lettered immediately. No manual basicAck/Nack,
 * which would double-ack against the container and kill the channel.
 */
@Slf4j
@Component
class ChatMessageConsumer {

  @Autowired
  ChatService chatService
  @Autowired
  SimpMessagingTemplate brokerTemplate

  @RabbitListener(queues = RabbitConfig.QUEUE, containerFactory = 'chatListenerContainerFactory')
  void receive(Map payload) {
    try {
      process(payload)
    } catch (TransientDataAccessException | DataAccessResourceFailureException e) {
      throw new TransientChatException("Database unavailable: ${e.message}", e)
    }
  }

  private void process(Map payload) {
    String roomId = payload.roomId as String
    Long senderId = payload.senderId as Long

    if (!ChatRooms.isParticipant(roomId, senderId)) {
      throw new IllegalArgumentException("Sender ${senderId} is not in room ${roomId}")  // -> DLQ
    }

    ChatMessage saved = chatService.saveMessage(payload.messageUuid as String, roomId, senderId, payload.content as String)
    ChatEvent event = chatService.toEvent(saved)

    // everyone viewing the room
    brokerTemplate.convertAndSend("/topic/chat.${roomId}".toString(), event)
    // unread badge / toast for the recipient wherever they are in the app
    brokerTemplate.convertAndSendToUser(saved.receiverId.toString(), '/queue/chat.notify', event)
  }
}
