package com.murad.app.matrimony


import groovy.util.logging.Slf4j
import org.springframework.amqp.rabbit.connection.Connection
import org.springframework.amqp.rabbit.connection.ConnectionFactory
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Value

@Slf4j
class RabbitHealthService {

  @Autowired
  ConnectionFactory connectionFactory   // auto-configured by spring-boot-starter-amqp

  @Value('${spring.rabbitmq.host:localhost}')
  String host

  @Value('${spring.rabbitmq.port:5672}')
  int port

  /** Fast TCP check: is anything listening on the broker port? */
  boolean isPortOpen(int timeoutMs = 1500) {
    Socket socket = new Socket()
    try {
      socket.connect(new InetSocketAddress(host, port), timeoutMs)
      return true
    } catch (IOException ignored) {
      return false
    } finally {
      try {
        socket.close()
      } catch (ignored) {
      }
    }
  }

  /** Full check: can we actually open an AMQP connection (auth, vhost, etc.)? */
  boolean isRabbitUp() {
    if (!isPortOpen()) {
      return false
    }
    Connection connection = null
    try {
      connection = connectionFactory.createConnection()
      return connection.isOpen()
    } catch (Exception e) {
      log.warn("RabbitMQ AMQP check failed: ${e.message}")
      return false
    } finally {
      try {
        connection?.close()
      } catch (ignored) {
      }
    }
  }

  Map status() {
    boolean portOpen = isPortOpen()
    boolean amqpOk = portOpen && isRabbitUp()
    [
      host    : host,
      port    : port,
      portOpen: portOpen,
      amqpOk  : amqpOk,
      status  : amqpOk ? 'UP' : 'DOWN'
    ]
  }
}
