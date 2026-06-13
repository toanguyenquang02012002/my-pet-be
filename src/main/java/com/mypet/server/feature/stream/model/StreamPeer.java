package com.mypet.server.feature.stream.model;

import org.springframework.web.socket.WebSocketSession;

public record StreamPeer(
        String roomId,
        String sessionId,
        String role,
        WebSocketSession session
) {
    public boolean isPublisher() {
        return "publisher".equals(role);
    }

    public boolean isSubscriber() {
        return "subscriber".equals(role);
    }
}
