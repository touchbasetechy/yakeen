package com.murad.app.matrimony.chat

import com.murad.app.matrimony.config.RabbitConfig
import groovy.util.logging.Slf4j
import org.springframework.amqp.rabbit.annotation.RabbitListener
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.dao.DataAccessResourceFailureException
import org.springframework.dao.TransientDataAccessException
import org.springframework.stereotype.Component

@Slf4j
@Component
class ChatMessageConsumer {

  @Autowired
  ChatMessageProcessingService processingService

  @RabbitListener(queues = RabbitConfig.QUEUE, containerFactory = 'chatListenerContainerFactory')
  void receive(Map payload) {
    try {
      processingService.process(payload)
    } catch (TransientDataAccessException | DataAccessResourceFailureException e) {
      throw new TransientChatException("Database unavailable: ${e.message}", e)
    }
  }
}
