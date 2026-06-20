package com.mypet.server.feature.auth.service;

import java.time.Duration;
import java.util.UUID;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

@Service
public class AccountLockService {
    private static final Duration LOCK_DURATION = Duration.ofMinutes(10);

    private final StringRedisTemplate redisTemplate;

    public AccountLockService(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    public void lock(UUID userId) {
        redisTemplate.opsForValue().set(lockedKey(userId), "true");
    }

    public void unlock(UUID userId) {
        redisTemplate.delete(lockedKey(userId));
    }

    public boolean isLocked(UUID userId) {

        System.out.println(redisTemplate.opsForValue());
        System.out.println(redisTemplate.opsForValue().get(lockedKey(userId)));
        return "true".equals(redisTemplate.opsForValue().get(lockedKey(userId)));
    }

    public void cacheLocked(UUID userId, boolean locked) {
        redisTemplate.opsForValue().set(
                lockedKey(userId),
                Boolean.toString(locked),
                LOCK_DURATION);
    }

    private String lockedKey(UUID userId) {
        return "auth:user:" + userId + ":locked";
    }
}
