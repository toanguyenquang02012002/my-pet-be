package com.mypet.server.feature.live.model;

import java.time.Instant;

public class LiveSession {
    private final String id;
    private final String title;
    private final String hostUserId;
    private final String roomName;
    private final Instant createdAt;
    private LiveStatus status;
    private Instant startedAt;
    private Instant endedAt;
    private Instant updatedAt;

    public LiveSession(String id, String title, String hostUserId, String roomName, Instant now) {
        this.id = id;
        this.title = title;
        this.hostUserId = hostUserId;
        this.roomName = roomName;
        this.createdAt = now;
        this.updatedAt = now;
        this.status = LiveStatus.CREATED;
    }

    public String id() {
        return id;
    }

    public String title() {
        return title;
    }

    public String hostUserId() {
        return hostUserId;
    }

    public String roomName() {
        return roomName;
    }

    public LiveStatus status() {
        return status;
    }

    public Instant startedAt() {
        return startedAt;
    }

    public Instant endedAt() {
        return endedAt;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public Instant updatedAt() {
        return updatedAt;
    }

    public void markLive(Instant now) {
        status = LiveStatus.LIVE;
        startedAt = now;
        endedAt = null;
        updatedAt = now;
    }

    public void markEnded(Instant now) {
        status = LiveStatus.ENDED;
        endedAt = now;
        updatedAt = now;
    }
}
