package com.mypet.server.feature.live.service;

import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import com.mypet.server.feature.live.model.LiveRole;
import java.time.Clock;
import java.time.Instant;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class LiveKitTokenService {
    private final String apiKey;
    private final String apiSecret;
    private final long tokenTtlSeconds;
    private final Clock clock;

    @Autowired
    public LiveKitTokenService(
            @Value("${mypet.livekit.api-key}") String apiKey,
            @Value("${mypet.livekit.api-secret}") String apiSecret,
            @Value("${mypet.livekit.token-ttl-seconds}") long tokenTtlSeconds) {
        this(apiKey, apiSecret, tokenTtlSeconds, Clock.systemUTC());
    }

    LiveKitTokenService(String apiKey, String apiSecret, long tokenTtlSeconds, Clock clock) {
        this.apiKey = apiKey;
        this.apiSecret = apiSecret;
        this.tokenTtlSeconds = tokenTtlSeconds;
        this.clock = clock;
    }

    public String token(String roomName, String identity, LiveRole role) {
        Instant now = clock.instant();
        Map<String, Object> videoGrant = new LinkedHashMap<>();
        videoGrant.put("roomJoin", true);
        videoGrant.put("room", roomName);
        videoGrant.put("canPublish", canPublish(role));
        videoGrant.put("canSubscribe", true);
        videoGrant.put("canPublishData", true);

        return JWT.create()
                .withIssuer(apiKey)
                .withSubject(identity)
                .withIssuedAt(Date.from(now))
                .withNotBefore(Date.from(now))
                .withExpiresAt(Date.from(now.plusSeconds(tokenTtlSeconds)))
                .withClaim("video", videoGrant)
                .sign(Algorithm.HMAC256(apiSecret));
    }

    public boolean canPublish(LiveRole role) {
        return role == LiveRole.HOST || role == LiveRole.CO_HOST || role == LiveRole.MODERATOR;
    }

    // step 1 tạo token
    public String egressToken(String roomName) {
        Instant now = clock.instant();

        Map<String, Object> videoGrant = new LinkedHashMap<>();
        videoGrant.put("roomRecord", true);
        videoGrant.put("room", roomName);

        return JWT.create()
                .withIssuer(apiKey)
                .withSubject("egress")
                .withIssuedAt(Date.from(now))
                .withNotBefore(Date.from(now))
                .withExpiresAt(Date.from(now.plusSeconds(tokenTtlSeconds)))
                .withClaim("video", videoGrant)
                .sign(Algorithm.HMAC256(apiSecret));
    }
}
