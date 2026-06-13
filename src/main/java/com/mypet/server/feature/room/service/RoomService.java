package com.mypet.server.feature.room.service;

import com.mypet.server.feature.room.model.RoomClient;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketSession;

@Component
public class RoomService {
    private static final String DIGITS = "0123456789";
    private final SecureRandom random = new SecureRandom();
    private final Map<String, Map<String, RoomClient>> rooms = new ConcurrentHashMap<>();
    private final Map<String, RoomClient> clientsBySessionId = new ConcurrentHashMap<>();

    public String createRoomId() {
        String roomId;
        do {
            roomId = randomDigits(6);
        } while (rooms.containsKey(roomId));
        rooms.putIfAbsent(roomId, new ConcurrentHashMap<>());
        return roomId;
    }

    public RoomClient join(String roomId, String clientId, String role, WebSocketSession session) {
        RoomClient client = new RoomClient(clientId, roomId, role, session);
        rooms.computeIfAbsent(roomId, ignored -> new ConcurrentHashMap<>())
                .put(clientId, client);
        clientsBySessionId.put(session.getId(), client);
        return client;
    }

    public Optional<RoomClient> findBySession(WebSocketSession session) {
        return Optional.ofNullable(clientsBySessionId.get(session.getId()));
    }

    public List<RoomClient> peers(RoomClient client) {
        return rooms.getOrDefault(client.roomId(), Map.of()).values().stream()
                .filter(peer -> !peer.clientId().equals(client.clientId()))
                .toList();
    }

    public List<RoomClient> leave(WebSocketSession session) {
        RoomClient client = clientsBySessionId.remove(session.getId());
        if (client == null) {
            return List.of();
        }

        Map<String, RoomClient> room = rooms.get(client.roomId());
        if (room == null) {
            return List.of();
        }

        room.remove(client.clientId());
        List<RoomClient> remainingPeers = new ArrayList<>(room.values());
        if (room.isEmpty()) {
            rooms.remove(client.roomId());
        }
        return remainingPeers;
    }

    public int roomCount() {
        return rooms.size();
    }

    public int peerCount(String roomId) {
        return rooms.getOrDefault(roomId, Map.of()).size();
    }

    private String randomDigits(int length) {
        StringBuilder value = new StringBuilder(length);
        for (int index = 0; index < length; index++) {
            value.append(DIGITS.charAt(random.nextInt(DIGITS.length())));
        }
        return value.toString();
    }
}
