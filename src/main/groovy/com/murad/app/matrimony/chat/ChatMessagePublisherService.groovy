package com.murad.app.matrimony.chat

import com.murad.app.matrimony.RabbitHealthService
import com.murad.app.matrimony.config.RabbitConfig
import groovy.util.logging.Slf4j
import org.springframework.amqp.AmqpException
import org.springframework.amqp.rabbit.connection.CorrelationData
import org.springframework.amqp.rabbit.core.RabbitTemplate
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.stereotype.Service

@Slf4j
@Service
class ChatMessagePublisherService {

  @Autowired
  RabbitTemplate rabbitTemplate
  @Autowired
  RabbitHealthService rabbitHealthService
  @Autowired
  ChatMessageProcessingService processingService

  /**
   * Publishes to RabbitMQ. If the broker is unreachable (or the publish fails
   * synchronously), processes the message directly so chat keeps working.
   * Broker-side nacks/returns are still reported by the callbacks in RabbitConfig.
   */
  void publish(Map chatMessage) {
    // Ensure a stable id so a message can't be saved twice if it ever takes both paths
    Map message = new LinkedHashMap(chatMessage)
    message.messageUuid = message.messageUuid ?: UUID.randomUUID().toString()

    if (!rabbitHealthService.isPortOpen(300)) {
      log.warn("RabbitMQ unreachable, using direct processing for room {}", message.roomId)
      fallback(message)
      return
    }

    try {
      rabbitTemplate.convertAndSend(
        RabbitConfig.EXCHANGE,
        RabbitConfig.ROUTING_KEY,
        message,
        new CorrelationData(message.messageUuid as String)
      )
    } catch (AmqpException e) {
      log.error("Rabbit publish failed ({}), using direct processing: {}", e.class.simpleName, e.message)
      fallback(message)
    }
  }

  private void fallback(Map message) {
    processingService.process(message)   // exceptions propagate to the caller on purpose
  }
}
