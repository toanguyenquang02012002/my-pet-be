package com.mypet.server.feature.signaling.viewmodel;

import com.fasterxml.jackson.databind.JsonNode;

public record SignalEnvelope(
        String type,
        String roomId,
        String fromClientId,
        String fromRole,
        JsonNode payload
) {
}
