package com.mypet.server.feature.chat.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mypet.server.feature.chat.model.ChatClient;
import com.mypet.server.feature.chat.model.ChatMessage;
import com.mypet.server.feature.chat.viewmodel.ChatInboundMessage;
import com.mypet.server.feature.chat.viewmodel.ChatOutboundMessage;
import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Service;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

@Service
public class ChatRoomService {
    private static final int MAX_MESSAGE_HISTORY = 50;

    private final ObjectMapper objectMapper;
    private final Map<String, Map<String, ChatClient>> rooms = new ConcurrentHashMap<>();
    private final Map<String, ChatClient> clientsBySessionId = new ConcurrentHashMap<>();
    private final Map<String, List<ChatMessage>> recentMessagesByRoom = new ConcurrentHashMap<>();

    public ChatRoomService(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public ChatClient join(String roomId, String clientId, String role, WebSocketSession session) {
        ChatClient client = new ChatClient(roomId, session.getId(), clientId, role, session);
        rooms.computeIfAbsent(roomId, ignored -> new ConcurrentHashMap<>())
                .put(session.getId(), client);
        clientsBySessionId.put(session.getId(), client);
        sendRecentHistory(client);
        return client;
    }

    public void leave(WebSocketSession session) {
        ChatClient client = clientsBySessionId.remove(session.getId());
        if (client == null) {
            return;
        }

        Map<String, ChatClient> room = rooms.get(client.roomId());
        if (room == null) {
            return;
        }

        room.remove(client.sessionId());
        if (room.isEmpty()) {
            rooms.remove(client.roomId());
        }
    }

    public ChatClient findBySession(WebSocketSession session) {
        return clientsBySessionId.get(session.getId());
    }

    public void handle(ChatClient sender, ChatInboundMessage inbound) {
        String type = cleanType(inbound.type());
        switch (type) {
            case "chat_message", "pet_command", "command_result" -> broadcastMessage(sender, inbound, type);
            case "typing" -> broadcastTyping(sender, inbound);
            default -> sendError(sender, "unsupported_type", "Unsupported chat message type: " + type);
        }
    }

    private void broadcastMessage(ChatClient sender, ChatInboundMessage inbound, String type) {
        String text = inbound.text() == null ? "" : inbound.text().trim();
        if (text.isEmpty()) {
            sendError(sender, "invalid_message", "text is required");
            return;
        }
        if (text.length() > 2_000) {
            sendError(sender, "invalid_message", "text must be <= 2000 characters");
            return;
        }

        Instant sentAt = Instant.now();
        String messageId = UUID.randomUUID().toString();
        ChatMessage message = new ChatMessage(
                type,
                sender.roomId(),
                messageId,
                inbound.clientMessageId(),
                sender.clientId(),
                sender.role(),
                text,
                inbound.success(),
                sentAt);
        appendHistory(message);

        send(sender, new ChatOutboundMessage(
                "message_ack",
                sender.roomId(),
                messageId,
                inbound.clientMessageId(),
                sender.clientId(),
                sender.role(),
                null,
                null,
                true,
                sentAt,
                null,
                null));

        broadcast(sender.roomId(), new ChatOutboundMessage(
                type,
                sender.roomId(),
                messageId,
                inbound.clientMessageId(),
                sender.clientId(),
                sender.role(),
                text,
                null,
                inbound.success(),
                sentAt,
                null,
                null));
    }

    private void broadcastTyping(ChatClient sender, ChatInboundMessage inbound) {
        broadcastExcept(sender.roomId(), sender.sessionId(), new ChatOutboundMessage(
                "typing",
                sender.roomId(),
                null,
                inbound.clientMessageId(),
                sender.clientId(),
                sender.role(),
                null,
                Boolean.TRUE.equals(inbound.isTyping()),
                null,
                Instant.now(),
                null,
                null));
    }

    private void sendRecentHistory(ChatClient client) {
        List<ChatMessage> history = recentMessagesByRoom.getOrDefault(client.roomId(), List.of());
        List<ChatMessage> snapshot;
        synchronized (history) {
            snapshot = new ArrayList<>(history);
        }

        for (ChatMessage item : snapshot) {
            send(client, new ChatOutboundMessage(
                    item.type(),
                    item.roomId(),
                    item.messageId(),
                    item.clientMessageId(),
                    item.fromClientId(),
                    item.fromRole(),
                    item.text(),
                    null,
                    item.success(),
                    item.sentAt(),
                    null,
                    null));
        }
    }

    private void appendHistory(ChatMessage message) {
        List<ChatMessage> history = recentMessagesByRoom.computeIfAbsent(
                message.roomId(),
                ignored -> java.util.Collections.synchronizedList(new ArrayList<>()));
        synchronized (history) {
            history.add(message);
            while (history.size() > MAX_MESSAGE_HISTORY) {
                history.remove(0);
            }
        }
    }

    private void broadcast(String roomId, ChatOutboundMessage outbound) {
        rooms.getOrDefault(roomId, Map.of())
                .values()
                .forEach(client -> send(client, outbound));
    }

    public void broadcastClientConnected(ChatClient client) {
        broadcast(client.roomId(), new ChatOutboundMessage(
                "client_connected",
                client.roomId(),
                null,
                null,
                client.clientId(),
                client.role(),
                null,
                null,
                true,
                Instant.now(),
                null,
                null));
    }

    private void broadcastExcept(String roomId, String excludedSessionId, ChatOutboundMessage outbound) {
        rooms.getOrDefault(roomId, Map.of())
                .values()
                .stream()
                .filter(client -> !client.sessionId().equals(excludedSessionId))
                .forEach(client -> send(client, outbound));
    }

    private void sendError(ChatClient client, String code, String message) {
        send(client, new ChatOutboundMessage(
                "error",
                client.roomId(),
                null,
                null,
                "server",
                "server",
                null,
                null,
                false,
                Instant.now(),
                code,
                message));
    }

    private void send(ChatClient client, ChatOutboundMessage outbound) {
        WebSocketSession session = client.session();
        if (!session.isOpen()) {
            return;
        }

        try {
            String payload = objectMapper.writeValueAsString(outbound);
            synchronized (session) {
                if (session.isOpen()) {
                    session.sendMessage(new TextMessage(payload));
                }
            }
        } catch (IOException | RuntimeException ignored) {
            leave(session);
        }
    }

    private String cleanType(String type) {
        return type == null ? "" : type.trim();
    }
}
