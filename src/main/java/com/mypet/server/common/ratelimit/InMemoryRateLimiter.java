package com.mypet.server.common.ratelimit;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

@Component
public class InMemoryRateLimiter {
    private final Map<String, Bucket> buckets = new ConcurrentHashMap<>();
    private final Clock clock;

    public InMemoryRateLimiter() {
        this(Clock.systemUTC());
    }

    InMemoryRateLimiter(Clock clock) {
        this.clock = clock;
    }

    public void check(String key, int limit, Duration window) {
        Instant now = clock.instant();

        Bucket bucket = buckets.compute(key, (ignored, current) -> {
            if (current == null || !now.isBefore(current.resetAt())) {
                return new Bucket(1, now.plus(window));
            }

            return new Bucket(current.count() + 1, current.resetAt());
        });

        if (bucket.count() > limit) {
            long retryAfter = Math.max(1, Duration.between(now, bucket.resetAt()).toSeconds());
            throw new RateLimitExceededException(
                    "Too many requests. Please retry later.",
                    (int) retryAfter);
        }
    }

    private record Bucket(
            int count,
            Instant resetAt) {
    }
}
