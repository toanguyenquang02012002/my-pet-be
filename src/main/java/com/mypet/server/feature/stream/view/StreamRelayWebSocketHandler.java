package com.mypet.server.feature.stream.view;

import com.mypet.server.feature.stream.model.StreamPeer;
import com.mypet.server.feature.stream.service.StreamRelayService;
import java.net.URLDecoder;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Map;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.BinaryMessage;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.BinaryWebSocketHandler;

@Component
public class StreamRelayWebSocketHandler extends BinaryWebSocketHandler {
    private static final Logger log = LoggerFactory.getLogger(StreamRelayWebSocketHandler.class);
    private static final int LOG_EVERY_N_FRAMES = 120;

    private final StreamRelayService streamRelayService;
    private long receivedFrames = 0;

    public StreamRelayWebSocketHandler(StreamRelayService streamRelayService) {
        this.streamRelayService = streamRelayService;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        String roomId = roomIdFrom(session.getUri());
        String role = roleFrom(session.getUri());
        if (!"publisher".equals(role) && !"subscriber".equals(role)) {
            session.close(CloseStatus.POLICY_VIOLATION.withReason("role must be publisher or subscriber"));
            return;
        }

        streamRelayService.join(roomId, role, session);
        notifyViewerCount(roomId);
        // log.info("Stream {} joined room {} ({}) uri={}", role, roomId,
        // session.getId(), session.getUri());
    }

    @Override
    protected void handleBinaryMessage(WebSocketSession session, BinaryMessage message) throws Exception {
        streamRelayService.broadcastFromPublisher(session, message);
        // log.info("Received binary frame from {} size={}",

        // session.getId(),

        // message.getPayloadLength()

        // );
        receivedFrames += 1;
        if (receivedFrames % LOG_EVERY_N_FRAMES == 0) {
            // log.info("Stream relay received {} binary frames; latest payload={} bytes",
            // receivedFrames,
            // message.getPayloadLength());
        }
    }

    @Override
    public void handleMessage(WebSocketSession session, WebSocketMessage<?> message) throws Exception {
        super.handleMessage(session, message);
    }

    // @Override
    // protected void handlePongMessage(WebSocketSession session, PongMessage
    // message) throws Exception {
    // // TODO Auto-generated method stub
    // super.handlePongMessage(session, message);
    // }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        StreamPeer peer = streamRelayService.findBySession(session);
        String roomId = peer != null ? peer.roomId() : null;
        streamRelayService.leave(session);
        if (roomId != null) {
            notifyViewerCount(roomId);
        }
        // log.info(
        // "Stream peer left ({}) status={} reason={}",
        // session.getId(),
        // status.getCode(),
        // status.getReason());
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
        return path.substring(lastSlash + 1);
    }

    private String roleFrom(URI uri) {
        if (uri == null || uri.getQuery() == null || uri.getQuery().isBlank()) {
            return "";
        }

        Map<String, String> query = Arrays.stream(uri.getQuery().split("&"))
                .map(part -> part.split("=", 2))
                .filter(parts -> parts.length == 2)
                .collect(Collectors.toMap(
                        parts -> decode(parts[0]),
                        parts -> decode(parts[1]),
                        (first, ignored) -> first));
        return query.getOrDefault("role", "");
    }

    private String decode(String value) {
        return URLDecoder.decode(value, StandardCharsets.UTF_8);
    }

    private void notifyViewerCount(String roomId) {
        try {
            WebSocketSession publisher = streamRelayService.publisher(roomId);

            if (publisher == null || !publisher.isOpen()) {
                return;
            }

            int count = streamRelayService.subscriberCount(roomId);

            publisher.sendMessage(
                    new TextMessage("""
                            {
                              "type":"viewer_count",
                              "count":%d
                            }
                            """.formatted(count)));

        } catch (Exception e) {
            log.error("Failed to send viewer count", e);
        }
    }
}
