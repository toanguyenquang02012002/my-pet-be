package com.mypet.server.feature.live.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.auth0.jwt.JWT;
import com.mypet.server.feature.live.model.LiveRole;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class LiveKitTokenServiceTests {

    @Test
    void tokenContainsLivekitVideoGrant() {
        Clock clock = Clock.fixed(Instant.parse("2030-06-13T08:00:00Z"), ZoneOffset.UTC);
        LiveKitTokenService service = new LiveKitTokenService("devkey", "devsecret", 3600, clock);

        String token = service.token("live-room", "host-1", LiveRole.HOST);
        var decoded = JWT.decode(token);

        assertThat(decoded.getSubject()).isEqualTo("host-1");
        assertThat(decoded.getIssuer()).isEqualTo("devkey");
        assertThat(decoded.getClaim("video").asMap())
                .containsEntry("roomJoin", true)
                .containsEntry("room", "live-room")
                .containsEntry("canPublish", true)
                .containsEntry("canSubscribe", true)
                .containsEntry("canPublishData", true);
    }
}
