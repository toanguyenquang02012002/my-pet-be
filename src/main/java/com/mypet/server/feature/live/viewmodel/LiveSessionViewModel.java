package com.mypet.server.feature.live.viewmodel;

import com.mypet.server.feature.live.model.LiveSession;
import com.mypet.server.feature.live.model.LiveStatus;
import java.time.Instant;

public record LiveSessionViewModel(
        String liveId,
        String title,
        String hostUserId,
        String room,
        LiveStatus status,
        Instant startedAt,
        Instant endedAt,
        Instant createdAt,
        Instant updatedAt
) {
    public static LiveSessionViewModel from(LiveSession session) {
        return new LiveSessionViewModel(
                session.id(),
                session.title(),
                session.hostUserId(),
                session.roomName(),
                session.status(),
                session.startedAt(),
                session.endedAt(),
                session.createdAt(),
                session.updatedAt()
        );
    }
}
