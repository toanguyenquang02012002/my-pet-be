package com.mypet.server.feature.stream.service;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.nio.ByteBuffer;
import org.junit.jupiter.api.Test;
import org.springframework.web.socket.BinaryMessage;
import org.springframework.web.socket.WebSocketSession;

class StreamRelayServiceTests {

    @Test
    void broadcastFromPublisherRemovesClosedSubscribersWithoutFailingPublisher() {
        StreamRelayService streamRelayService = new StreamRelayService();
        WebSocketSession publisher = session("publisher-session", true);
        WebSocketSession closedSubscriber = session("subscriber-session", false);

        streamRelayService.join("room-1", "publisher", publisher);
        streamRelayService.join("room-1", "subscriber", closedSubscriber);

        BinaryMessage frame = new BinaryMessage(ByteBuffer.wrap(new byte[] {1, 2, 3}));

        assertThatCode(() -> streamRelayService.broadcastFromPublisher(publisher, frame))
                .doesNotThrowAnyException();
        assertThat(streamRelayService.subscriberCount("room-1")).isZero();
    }

    private WebSocketSession session(String id, boolean open) {
        WebSocketSession session = mock(WebSocketSession.class);
        when(session.getId()).thenReturn(id);
        when(session.isOpen()).thenReturn(open);
        return session;
    }
}
