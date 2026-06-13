package com.mypet.server.config;

import com.mypet.server.feature.chat.view.ChatWebSocketHandler;
import com.mypet.server.feature.signaling.view.SignalingWebSocketHandler;
import com.mypet.server.feature.stream.view.StreamRelayWebSocketHandler;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;
import org.springframework.web.socket.server.standard.ServletServerContainerFactoryBean;

@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {
    private final SignalingWebSocketHandler signalingWebSocketHandler;
    private final StreamRelayWebSocketHandler streamRelayWebSocketHandler;
    private final ChatWebSocketHandler chatWebSocketHandler;
    private final String[] allowedOrigins;

    public WebSocketConfig(
            SignalingWebSocketHandler signalingWebSocketHandler,
            StreamRelayWebSocketHandler streamRelayWebSocketHandler,
            ChatWebSocketHandler chatWebSocketHandler,
            @Value("${mypet.signaling.allowed-origins:*}") String allowedOrigins) {
        this.signalingWebSocketHandler = signalingWebSocketHandler;
        this.streamRelayWebSocketHandler = streamRelayWebSocketHandler;
        this.chatWebSocketHandler = chatWebSocketHandler;
        this.allowedOrigins = allowedOrigins.split(",");
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(signalingWebSocketHandler, "/ws/signaling")
                .setAllowedOriginPatterns(allowedOrigins);
        registry.addHandler(streamRelayWebSocketHandler, "/ws/stream/{roomId}")
                .setAllowedOriginPatterns(allowedOrigins);
        registry.addHandler(chatWebSocketHandler, "/ws/chat/{roomId}")
                .setAllowedOriginPatterns(allowedOrigins);
    }

    @Bean
    public ServletServerContainerFactoryBean createWebSocketContainer() {
        ServletServerContainerFactoryBean container = new ServletServerContainerFactoryBean();
        container.setMaxTextMessageBufferSize(1024 * 1024);
        container.setMaxBinaryMessageBufferSize(1024 * 1024);
        container.setAsyncSendTimeout(30_000L);
        container.setMaxSessionIdleTimeout(0L);
        return container;

    }
}
