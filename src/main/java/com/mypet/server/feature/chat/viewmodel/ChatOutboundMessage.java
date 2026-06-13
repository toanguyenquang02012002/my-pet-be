package com.mypet.server.feature.chat.viewmodel;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ChatOutboundMessage(
        String type,
        String roomId,
        String messageId,
        String clientMessageId,
        String fromClientId,
        String fromRole,
        String text,
        Boolean isTyping,
        Boolean success,
        Instant sentAt,
        String code,
        String message
) {
}
