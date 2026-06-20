package com.mypet.server.feature.live.service;

import com.mypet.server.feature.live.model.LiveRole;
import com.mypet.server.feature.live.model.LiveSession;
import com.mypet.server.feature.live.model.LiveStatus;
import com.mypet.server.feature.live.viewmodel.LiveTokenResponse;
import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class LiveSessionService {
    private final Map<String, LiveSession> sessions = new ConcurrentHashMap<>();
    private final LiveKitTokenService tokenService;
    private final String liveKitUrl;
    private final Clock clock;
    private final LiveTokenCache tokenCache;

    @Autowired
    public LiveSessionService(
            LiveKitTokenService tokenService,
            @Value("${mypet.livekit.url}") String liveKitUrl,
            LiveTokenCache tokenCache) {
        this(tokenService, liveKitUrl, Clock.systemUTC(), tokenCache);
    }

    LiveSessionService(LiveKitTokenService tokenService, String liveKitUrl, Clock clock, LiveTokenCache tokenCache) {
        this.tokenService = tokenService;
        this.liveKitUrl = liveKitUrl;
        this.clock = clock;
        this.tokenCache = tokenCache;
    }

    public LiveSession create(String title, String hostUserId) {
        Instant now = clock.instant();
        String liveId = UUID.randomUUID().toString();
        String roomName = "live-" + liveId;
        LiveSession session = new LiveSession(liveId, title, hostUserId, roomName, now);
        sessions.put(liveId, session);
        return session;
    }

    public LiveTokenResponse start(String liveId, String hostUserId) {
        LiveSession session = require(liveId);
        synchronized (session) {
            requireHost(session, hostUserId);
            if (session.status() == LiveStatus.ENDED) {
                throw new IllegalStateException("Live session already ended");
            }
            if (session.status() != LiveStatus.LIVE) {
                session.markLive(clock.instant());
            }
            return tokenResponse(session, session.hostUserId(), LiveRole.HOST);
        }
    }

    public LiveTokenResponse join(String liveId, String userId, LiveRole role) {
        LiveSession session = require(liveId);
        return join(session, userId, role);
    }

    public LiveTokenResponse joinCurrent(String userId, LiveRole role) {
        LiveSession session = sessions.values().stream()
                .filter(candidate -> candidate.status() == LiveStatus.LIVE)
                .max(Comparator.comparing(LiveSession::updatedAt))
                .orElseThrow(() -> new NoSuchElementException("No live session is running"));
        return join(session, userId, role);
    }

    private LiveTokenResponse join(LiveSession session, String userId, LiveRole role) {
        LiveRole resolvedRole = role == null ? LiveRole.VIEWER : role;
        synchronized (session) {
            if (session.status() != LiveStatus.LIVE) {
                throw new IllegalStateException("Live session is not running");
            }
            if (resolvedRole == LiveRole.HOST && !session.hostUserId().equals(userId)) {
                throw new IllegalArgumentException("Only the host can join as HOST");
            }
            return tokenResponse(session, userId, resolvedRole);
        }
    }

    public LiveSession end(String liveId, String hostUserId) {
        LiveSession session = require(liveId);
        synchronized (session) {
            requireHost(session, hostUserId);
            if (session.status() != LiveStatus.ENDED) {
                session.markEnded(clock.instant());
            }
            return session;
        }
    }

    public LiveSession find(String liveId) {
        return require(liveId);
    }

    private LiveTokenResponse tokenResponse(LiveSession session, String userId, LiveRole role) {
        return tokenCache.get(session.id(), userId, role)
                .orElseGet(() -> {
                    LiveTokenResponse response = new LiveTokenResponse(
                            session.id(),
                            session.roomName(),
                            liveKitUrl,
                            tokenService.token(session.roomName(), userId, role),
                            role,
                            tokenService.canPublish(role),
                            true,
                            session.status());
                    tokenCache.put(session.id(), userId, role, response);
                    return response;
                });
    }

    private LiveSession require(String liveId) {
        LiveSession session = sessions.get(liveId);
        if (session == null) {
            throw new NoSuchElementException("Live session not found");
        }
        return session;
    }

    private void requireHost(LiveSession session, String hostUserId) {
        if (!session.hostUserId().equals(hostUserId)) {
            throw new IllegalArgumentException("Only the host can change this live session");
        }
    }
}
