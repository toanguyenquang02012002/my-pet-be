package com.mypet.server.feature.signaling.view;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mypet.server.feature.room.model.RoomClient;
import com.mypet.server.feature.room.service.RoomService;
import com.mypet.server.feature.signaling.viewmodel.ErrorViewModel;
import com.mypet.server.feature.signaling.viewmodel.PeerEventViewModel;
import com.mypet.server.feature.signaling.viewmodel.SignalEnvelope;
import com.mypet.server.feature.signaling.viewmodel.SignalMessage;
import com.mypet.server.feature.signaling.viewmodel.WebSocketResponse;
import java.io.IOException;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

@Component
public class SignalingWebSocketHandler extends TextWebSocketHandler {
    private static final Logger log = LoggerFactory.getLogger(SignalingWebSocketHandler.class);

    private final ObjectMapper objectMapper;
    private final RoomService roomService;

    public SignalingWebSocketHandler(ObjectMapper objectMapper, RoomService roomService) {
        this.objectMapper = objectMapper;
        this.roomService = roomService;
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        SignalMessage signal = objectMapper.readValue(message.getPayload(), SignalMessage.class);
        if (signal.type() == null || signal.type().isBlank()) {
            sendError(session, "missing_type", "Message must include type.");
            return;
        }

        switch (signal.type()) {
            case "create" -> handleCreate(session, signal);
            case "join" -> handleJoin(session, signal);
            case "offer", "answer", "ice-candidate", "hangup", "typing" -> relayToPeers(session, signal);
            case "leave" -> handleLeave(session);
            default -> sendError(session, "unknown_type", "Unsupported type: " + signal.type());
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) throws Exception {
        notifyLeave(session);
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        log.info("Client connected: {}", session.getId());
        super.afterConnectionEstablished(session);
    }

    private void handleCreate(WebSocketSession session, SignalMessage signal) throws IOException {
        String roomId = roomService.createRoomId();
        String clientId = firstNonBlank(signal.clientId(), UUID.randomUUID().toString());
        String role = firstNonBlank(signal.role(), "mac");
        RoomClient client = roomService.join(roomId, clientId, role, session);
        send(session, "created", peerEvent(client));
        // log.info("Created signaling room {} by {}", roomId, client.role());
    }

    private void handleJoin(WebSocketSession session, SignalMessage signal) throws IOException {
        if (signal.roomId() == null || signal.roomId().isBlank()) {
            sendError(session, "missing_room", "Join message must include roomId.");
            return;
        }

        String clientId = firstNonBlank(signal.clientId(), UUID.randomUUID().toString());
        String role = firstNonBlank(signal.role(), "peer");
        RoomClient client = roomService.join(signal.roomId(), clientId, role, session);
        send(session, "joined", peerEvent(client));
        broadcast(client, "peer-joined", peerEvent(client));
        // log.info("{} joined room {} as {}", client.clientId(), client.roomId(),
        // client.role());
    }

    private void relayToPeers(WebSocketSession session, SignalMessage signal) throws IOException {
        RoomClient sender = roomService.findBySession(session).orElse(null);
        if (sender == null) {
            sendError(session, "not_joined", "Join or create a room before sending signaling data.");
            return;
        }

        SignalEnvelope envelope = new SignalEnvelope(
                signal.type(),
                sender.roomId(),
                sender.clientId(),
                sender.role(),
                signal.payload() == null ? objectMapper.createObjectNode() : signal.payload());

        for (RoomClient peer : roomService.peers(sender)) {
            sendRaw(peer.session(), envelope);
        }
    }

    private void handleLeave(WebSocketSession session) throws IOException {
        notifyLeave(session);
        send(session, "left", true);
    }

    private void notifyLeave(WebSocketSession session) throws IOException {
        RoomClient leavingClient = roomService.findBySession(session).orElse(null);
        if (leavingClient == null) {
            return;
        }

        var peers = roomService.leave(session);
        for (RoomClient peer : peers) {
            send(peer.session(), "peer-left", peerEvent(leavingClient));
        }
        // log.info("{} left room {}", leavingClient.clientId(),
        // leavingClient.roomId());
    }

    private void broadcast(RoomClient sender, String type, Object payload) throws IOException {
        for (RoomClient peer : roomService.peers(sender)) {
            send(peer.session(), type, payload);
        }
    }

    private void sendError(WebSocketSession session, String code, String message) throws IOException {
        send(session, "error", new ErrorViewModel(code, message));
    }

    private void send(WebSocketSession session, String type, Object payload) throws IOException {
        sendRaw(session, new WebSocketResponse<>(type, payload));
    }

    private void sendRaw(WebSocketSession session, Object envelope) throws IOException {
        if (session.isOpen()) {
            session.sendMessage(new TextMessage(objectMapper.writeValueAsString(envelope)));
        }
    }

    private PeerEventViewModel peerEvent(RoomClient client) {
        return new PeerEventViewModel(
                client.roomId(),
                client.clientId(),
                client.role(),
                roomService.peerCount(client.roomId()));
    }

    private String firstNonBlank(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }
}
