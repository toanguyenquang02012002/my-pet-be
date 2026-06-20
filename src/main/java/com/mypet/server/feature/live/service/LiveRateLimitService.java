package com.mypet.server.feature.live.service;

import com.mypet.server.common.ratelimit.InMemoryRateLimiter;
import java.time.Duration;
import org.springframework.stereotype.Service;

@Service
public class LiveRateLimitService {
    private final InMemoryRateLimiter rateLimiter;

    public LiveRateLimitService(InMemoryRateLimiter rateLimiter) {
        this.rateLimiter = rateLimiter;
    }

    public void checkCreate(String ip, String userId) {
        rateLimiter.check("live:create:ip:" + ip, 20, Duration.ofMinutes(1));
        rateLimiter.check("live:create:user:" + userId, 5, Duration.ofMinutes(1));
    }

    public void checkStart(String ip, String liveId, String userId) {
        rateLimiter.check("live:start:ip:" + ip, 30, Duration.ofMinutes(1));
        rateLimiter.check("live:start:user:" + userId, 10, Duration.ofMinutes(1));
        rateLimiter.check("live:start:live:" + liveId, 10, Duration.ofMinutes(1));
    }

    public void checkJoin(String ip, String liveId, String userId) {
        rateLimiter.check("live:join:ip:" + ip, 60, Duration.ofMinutes(1));
        rateLimiter.check("live:join:user:" + userId, 30, Duration.ofMinutes(1));
        rateLimiter.check("live:join:live:" + liveId, 300, Duration.ofMinutes(1));
    }

    public void checkEgressStart(String ip, String liveId) {
        rateLimiter.check("live:egress:start:ip:" + ip, 10, Duration.ofMinutes(1));
        rateLimiter.check("live:egress:start:live:" + liveId, 3, Duration.ofMinutes(1));
    }
}
