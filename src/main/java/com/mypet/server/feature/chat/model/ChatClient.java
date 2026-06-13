package com.mypet.server.feature.chat.model;

import org.springframework.web.socket.WebSocketSession;

public record ChatClient(
        String roomId,
        String sessionId,
        String clientId,
        String role,
        WebSocketSession session
) {
}
