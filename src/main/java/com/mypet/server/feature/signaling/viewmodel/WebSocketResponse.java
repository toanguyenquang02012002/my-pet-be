package com.mypet.server.feature.signaling.viewmodel;

public record WebSocketResponse<T>(
        String type,
        T payload
) {
}
