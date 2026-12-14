package com.murad.app.matrimony.config

import com.murad.app.matrimony.websocket.ChatChannelInterceptor
import com.murad.app.matrimony.websocket.ChatHandshakeHandler
import com.murad.app.matrimony.websocket.SessionAuthHandshakeInterceptor
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Configuration
import org.springframework.core.Ordered
import org.springframework.messaging.simp.config.ChannelRegistration
import org.springframework.messaging.simp.config.MessageBrokerRegistry
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker
import org.springframework.web.socket.config.annotation.StompEndpointRegistry
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer

/**
 * The ONE WebSocket config (delete com.app.matrimony.WebSocketConfig).
 *
 * Endpoint /ws/chat matches application.yml (/ws/** permitAll + filters 'none').
 * Because the Spring Security filter chain is bypassed for /ws/**, authentication is
 * done by SessionAuthHandshakeInterceptor, which reads the SecurityContext from the HttpSession.
 *
 * Allowed origins = app.baseUrl + chat.allowedOriginPatterns. The default adds localhost
 * patterns for dev (Grails listens on 8082 behind nginx, not on app.baseUrl's 8080);
 * set `chat.allowedOriginPatterns: ''` in the production environment block.
 */
@Configuration
@EnableWebSocketMessageBroker
class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

  @Value('${app.baseUrl:http://localhost:8080}')
  String baseUrl

  @Value('${chat.allowedOriginPatterns:http://localhost:*,http://127.0.0.1:*}')
  String[] extraOriginPatterns

  @Override
  void configureMessageBroker(MessageBrokerRegistry registry) {
    registry.enableSimpleBroker('/topic', '/queue')
    registry.setApplicationDestinationPrefixes('/app')
    registry.setUserDestinationPrefix('/user')
  }

  @Override
  void registerStompEndpoints(StompEndpointRegistry registry) {
    // Grails' UrlMappingsHandlerMapping (with the "/**" catch-all in UrlMappings.groovy) would
    // otherwise answer /ws/chat/** before the SockJS handler mapping gets a chance.
    registry.setOrder(Ordered.HIGHEST_PRECEDENCE)

    String[] origins = ([baseUrl] + (extraOriginPatterns?.toList() ?: [])).findAll { it?.trim() } as String[]
    println ">>> WebSocketConfig loaded, registering /ws/chat"
    registry.addEndpoint('/ws/chat')
      .setHandshakeHandler(new ChatHandshakeHandler())
      .addInterceptors(new SessionAuthHandshakeInterceptor())
      .setAllowedOriginPatterns(origins)
      .withSockJS()
  }

  @Override
  void configureClientInboundChannel(ChannelRegistration registration) {
    registration.interceptors(new ChatChannelInterceptor())
  }
}
