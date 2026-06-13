package com.mypet.server.feature.signaling.viewmodel;

import com.fasterxml.jackson.databind.JsonNode;

public record SignalMessage(
        String type,
        String roomId,
        String clientId,
        String role,
        JsonNode payload
) {
}
