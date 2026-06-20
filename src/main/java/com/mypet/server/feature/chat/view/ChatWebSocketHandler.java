package com.mypet.server.feature.chat.view;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mypet.server.feature.chat.model.ChatClient;
import com.mypet.server.feature.chat.service.ChatRoomService;
import com.mypet.server.feature.chat.viewmodel.ChatInboundMessage;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

@Component
public class ChatWebSocketHandler extends TextWebSocketHandler {
    private final ChatRoomService chatRoomService;
    private final ObjectMapper objectMapper;

    public ChatWebSocketHandler(ChatRoomService chatRoomService, ObjectMapper objectMapper) {
        this.chatRoomService = chatRoomService;
        this.objectMapper = objectMapper;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        String roomId = roomIdFrom(session.getUri());
        String role = queryValue(session.getUri(), "role", "unknown");
        String clientId = queryValue(session.getUri(), "clientId", "client-" + UUID.randomUUID());

        if (roomId.isBlank()) {
            session.close(CloseStatus.POLICY_VIOLATION.withReason("roomId is required"));
            return;
        }

        chatRoomService.join(roomId, clientId, role, session);

        String payload = """
                {
                  "type":"client_connected",
                  "roomId":"%s",
                  "clientId":"%s",
                  "role":"%s"
                }
                """.formatted(roomId, clientId, role);
        session.sendMessage(new TextMessage(payload));

        ChatClient client = chatRoomService.join(roomId, clientId, role, session);
        chatRoomService.broadcastClientConnected(client);
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        ChatClient sender = chatRoomService.findBySession(session);
        if (sender == null) {
            session.close(CloseStatus.POLICY_VIOLATION.withReason("chat client is not registered"));
            return;
        }

        try {
            ChatInboundMessage inbound = objectMapper.readValue(message.getPayload(), ChatInboundMessage.class);
            chatRoomService.handle(sender, inbound);
        } catch (Exception exception) {
            chatRoomService.handle(sender, new ChatInboundMessage(
                    "chat_message",
                    null,
                    "Không đọc được message JSON: " + exception.getMessage(),
                    null,
                    false));
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        chatRoomService.leave(session);
    }

    private String roomIdFrom(URI uri) {
        if (uri == null) {
            return "default";
        }

        String path = uri.getPath();
        int lastSlash = path.lastIndexOf('/');
        if (lastSlash < 0 || lastSlash == path.length() - 1) {
            return "default";
        }
        return decode(path.substring(lastSlash + 1));
    }

    private String queryValue(URI uri, String key, String defaultValue) {
        if (uri == null || uri.getQuery() == null || uri.getQuery().isBlank()) {
            return defaultValue;
        }

        Map<String, String> query = Arrays.stream(uri.getQuery().split("&"))
                .map(part -> part.split("=", 2))
                .filter(parts -> parts.length == 2)
                .collect(Collectors.toMap(
                        parts -> decode(parts[0]),
                        parts -> decode(parts[1]),
                        (first, ignored) -> first));
        return query.getOrDefault(key, defaultValue);
    }

    private String decode(String value) {
        return URLDecoder.decode(value, StandardCharsets.UTF_8);
    }
}
