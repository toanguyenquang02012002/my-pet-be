package com.mypet.server.feature.stream.service;

import com.mypet.server.feature.stream.model.StreamPeer;
import com.mypet.server.feature.stream.viewmodel.StreamStatsViewModel;
import jakarta.annotation.PreDestroy;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.stereotype.Service;
import org.springframework.web.socket.BinaryMessage;
import org.springframework.web.socket.WebSocketSession;

@Service
public class StreamRelayService {
    private final Map<String, Map<String, StreamPeer>> rooms = new ConcurrentHashMap<>();
    private final Map<String, StreamPeer> peersBySessionId = new ConcurrentHashMap<>();
    private final Map<String, AtomicLong> receivedFramesByRoom = new ConcurrentHashMap<>();
    private final Map<String, AtomicLong> receivedBytesByRoom = new ConcurrentHashMap<>();
    private final Set<String> sendingSessionIds = ConcurrentHashMap.newKeySet();
    private final ExecutorService subscriberSendExecutor = Executors.newFixedThreadPool(
            Math.max(2, Runtime.getRuntime().availableProcessors()),
            task -> {
                Thread thread = new Thread(task, "stream-subscriber-send");
                thread.setDaemon(true);
                return thread;
            });

    public StreamPeer join(String roomId, String role, WebSocketSession session) {
        StreamPeer peer = new StreamPeer(roomId, session.getId(), role, session);
        rooms.computeIfAbsent(roomId, ignored -> new ConcurrentHashMap<>())
                .put(session.getId(), peer);
        peersBySessionId.put(session.getId(), peer);
        return peer;
    }

    public void leave(WebSocketSession session) {
        StreamPeer peer = peersBySessionId.remove(session.getId());
        if (peer == null) {
            return;
        }

        sendingSessionIds.remove(peer.sessionId());
        Map<String, StreamPeer> room = rooms.get(peer.roomId());
        if (room == null) {
            return;
        }

        room.remove(peer.sessionId());
        if (room.isEmpty()) {
            rooms.remove(peer.roomId());
        }
    }

    public void broadcastFromPublisher(WebSocketSession sender, BinaryMessage frame) {
        StreamPeer senderPeer = peersBySessionId.get(sender.getId());
        if (senderPeer == null || !senderPeer.isPublisher()) {
            return;
        }

        Map<String, StreamPeer> room = rooms.getOrDefault(senderPeer.roomId(), Map.of());
        receivedFramesByRoom.computeIfAbsent(senderPeer.roomId(), ignored -> new AtomicLong()).incrementAndGet();
        receivedBytesByRoom.computeIfAbsent(senderPeer.roomId(), ignored -> new AtomicLong()).addAndGet(frame.getPayloadLength());

        byte[] payload = copyPayload(frame);
        for (StreamPeer peer : room.values()) {
            if (peer.isSubscriber()) {
                sendFrameToSubscriber(peer, payload);
            }
        }
    }

    public int peerCount(String roomId) {
        return rooms.getOrDefault(roomId, Map.of()).size();
    }

    public int subscriberCount(String roomId) {
        return (int) rooms.getOrDefault(roomId, Map.of())
                .values()
                .stream()
                .filter(StreamPeer::isSubscriber)
                .count();
    }

    public WebSocketSession publisher(String roomId) {
        return rooms.getOrDefault(roomId, Map.of())
                .values()
                .stream()
                .filter(StreamPeer::isPublisher)
                .map(StreamPeer::session)
                .findFirst()
                .orElse(null);
    }

    public StreamStatsViewModel stats(String roomId) {
        Map<String, StreamPeer> room = rooms.getOrDefault(roomId, Map.of());
        long publishers = room.values().stream().filter(StreamPeer::isPublisher).count();
        long subscribers = room.values().stream().filter(StreamPeer::isSubscriber).count();
        long frames = receivedFramesByRoom.getOrDefault(roomId, new AtomicLong()).get();
        long bytes = receivedBytesByRoom.getOrDefault(roomId, new AtomicLong()).get();

        return new StreamStatsViewModel(
                roomId,
                publishers,
                subscribers,
                room.size(),
                frames,
                bytes
        );
    }

    public StreamPeer findBySession(WebSocketSession session) {
        return peersBySessionId.get(session.getId());
    }

    @PreDestroy
    void shutdown() throws InterruptedException {
        subscriberSendExecutor.shutdown();
        if (!subscriberSendExecutor.awaitTermination(3, TimeUnit.SECONDS)) {
            subscriberSendExecutor.shutdownNow();
        }
    }

    private void sendFrameToSubscriber(StreamPeer peer, byte[] payload) {
        if (!peer.session().isOpen()) {
            removePeer(peer);
            return;
        }

        if (!sendingSessionIds.add(peer.sessionId())) {
            return;
        }

        try {
            subscriberSendExecutor.execute(() -> {
                try {
                    if (peer.session().isOpen()) {
                        peer.session().sendMessage(new BinaryMessage(ByteBuffer.wrap(payload).asReadOnlyBuffer()));
                    }
                } catch (IOException | RuntimeException exception) {
                    removePeer(peer);
                } finally {
                    sendingSessionIds.remove(peer.sessionId());
                }
            });
        } catch (RejectedExecutionException exception) {
            sendingSessionIds.remove(peer.sessionId());
        }
    }

    private void removePeer(StreamPeer peer) {
        peersBySessionId.remove(peer.sessionId(), peer);
        sendingSessionIds.remove(peer.sessionId());

        Map<String, StreamPeer> room = rooms.get(peer.roomId());
        if (room == null) {
            return;
        }

        room.remove(peer.sessionId(), peer);
        if (room.isEmpty()) {
            rooms.remove(peer.roomId(), room);
        }
    }

    private byte[] copyPayload(BinaryMessage frame) {
        ByteBuffer buffer = frame.getPayload().asReadOnlyBuffer();
        byte[] payload = new byte[buffer.remaining()];
        buffer.get(payload);
        return payload;
    }
}
