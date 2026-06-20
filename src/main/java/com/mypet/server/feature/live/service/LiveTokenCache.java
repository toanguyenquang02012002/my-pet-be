package com.mypet.server.feature.live.service;

import com.mypet.server.feature.live.model.LiveRole;
import com.mypet.server.feature.live.viewmodel.LiveTokenResponse;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

@Component
public class LiveTokenCache {
    private static final Duration TOKEN_REUSE_WINDOW = Duration.ofSeconds(20);

    private final Map<Key, Entry> tokens = new ConcurrentHashMap<>();
    private final Clock clock;

    public LiveTokenCache() {
        this(Clock.systemUTC());
    }

    LiveTokenCache(Clock clock) {
        this.clock = clock;
    }

    public Optional<LiveTokenResponse> get(String liveId, String userId, LiveRole role) {
        Key key = new Key(liveId, userId, role);
        Entry entry = tokens.get(key);
        Instant now = clock.instant();

        if (entry == null || !now.isBefore(entry.expiresAt())) {
            tokens.remove(key);
            return Optional.empty();
        }

        return Optional.of(entry.response());
    }

    public void put(String liveId, String userId, LiveRole role, LiveTokenResponse response) {
        tokens.put(
                new Key(liveId, userId, role),
                new Entry(response, clock.instant().plus(TOKEN_REUSE_WINDOW)));
    }

    private record Key(String liveId, String userId, LiveRole role) {
    }

    private record Entry(LiveTokenResponse response, Instant expiresAt) {
    }
}