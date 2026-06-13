package com.mypet.server.feature.chat.model;

import java.time.Instant;

public record ChatMessage(
        String type,
        String roomId,
        String messageId,
        String clientMessageId,
        String fromClientId,
        String fromRole,
        String text,
        Boolean success,
        Instant sentAt
) {
}
