package com.mypet.server.feature.room.model;

import org.springframework.web.socket.WebSocketSession;

public record RoomClient(
        String clientId,
        String roomId,
        String role,
        WebSocketSession session
) {
}
