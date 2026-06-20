package com.mypet.server.feature.auth.service;

import com.auth0.jwt.JWT;
import com.auth0.jwt.JWTVerifier;
import com.auth0.jwt.algorithms.Algorithm;
import com.auth0.jwt.interfaces.DecodedJWT;
import com.mypet.server.feature.auth.model.AppUser;
import java.time.Clock;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class AppJwtService {
    private final String jwtSecret;
    private final long ttlSeconds;
    private final Clock clock;

    @Autowired
    public AppJwtService(
            @Value("${mypet.auth.jwt-secret}") String jwtSecret,
            @Value("${mypet.auth.jwt-ttl-seconds}") long ttlSeconds) {
        this(jwtSecret, ttlSeconds, Clock.systemUTC());
    }

    AppJwtService(String jwtSecret, long ttlSeconds, Clock clock) {
        this.jwtSecret = jwtSecret;
        this.ttlSeconds = ttlSeconds;
        this.clock = clock;
    }

    public String createToken(AppUser user) {
        Instant now = clock.instant();
        return JWT.create()
                .withIssuer("my-pet-server")
                .withSubject(user.id().toString())
                .withClaim("email", user.email())
                .withClaim("role", user.role().name())
                .withJWTId(UUID.randomUUID().toString())
                .withIssuedAt(Date.from(now))
                .withNotBefore(Date.from(now))
                .withExpiresAt(Date.from(now.plusSeconds(ttlSeconds)))
                .sign(Algorithm.HMAC256(jwtSecret));
    }

    public DecodedJWT verify(String token) {
        JWTVerifier verifier = JWT.require(Algorithm.HMAC256(jwtSecret))
                .withIssuer("my-pet-server")
                .build();
        return verifier.verify(token);
    }

    public UUID userId(String token) {
        return UUID.fromString(verify(token).getSubject());
    }
}
