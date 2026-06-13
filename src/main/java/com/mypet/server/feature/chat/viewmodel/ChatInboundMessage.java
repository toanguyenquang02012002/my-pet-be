package com.mypet.server.feature.chat.viewmodel;

public record ChatInboundMessage(
        String type,
        String clientMessageId,
        String text,
        Boolean isTyping,
        Boolean success
) {
}
