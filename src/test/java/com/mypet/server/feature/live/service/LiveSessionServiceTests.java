package com.mypet.server.feature.live.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.mypet.server.feature.live.model.LiveRole;
import com.mypet.server.feature.live.model.LiveStatus;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class LiveSessionServiceTests {

    @Test
    void hostCanStartAndViewerCanJoinRunningLive() {
        Clock clock = Clock.fixed(Instant.parse("2030-06-13T08:00:00Z"), ZoneOffset.UTC);
        LiveKitTokenService tokenService = new LiveKitTokenService("devkey", "devsecret", 3600, clock);
        LiveSessionService service = new LiveSessionService(
                tokenService,
                "ws://localhost:7880",
                clock,
                new LiveTokenCache(clock));

        var session = service.create("My Pet Live", "host-1");
        var hostToken = service.start(session.id(), "host-1");
        var viewerToken = service.join(session.id(), "viewer-1", LiveRole.VIEWER);

        assertThat(hostToken.status()).isEqualTo(LiveStatus.LIVE);
        assertThat(hostToken.canPublish()).isTrue();
        assertThat(viewerToken.canPublish()).isFalse();
        assertThat(viewerToken.room()).isEqualTo(session.roomName());
        assertThat(viewerToken.url()).isEqualTo("ws://localhost:7880");
    }

    @Test
    void viewerCanJoinCurrentRunningLiveWithoutKnowingLiveId() {
        Clock clock = Clock.fixed(Instant.parse("2030-06-13T08:00:00Z"), ZoneOffset.UTC);
        LiveKitTokenService tokenService = new LiveKitTokenService("devkey", "devsecret", 3600, clock);
        LiveSessionService service = new LiveSessionService(
                tokenService,
                "ws://localhost:7880",
                clock,
                new LiveTokenCache(clock));

        var session = service.create("My Pet Live", "host-1");
        service.start(session.id(), "host-1");
        var viewerToken = service.joinCurrent("viewer-1", LiveRole.VIEWER);

        assertThat(viewerToken.liveId()).isEqualTo(session.id());
        assertThat(viewerToken.canPublish()).isFalse();
    }

    @Test
    void viewerCannotJoinBeforeLiveStarts() {
        Clock clock = Clock.fixed(Instant.parse("2030-06-13T08:00:00Z"), ZoneOffset.UTC);
        LiveKitTokenService tokenService = new LiveKitTokenService("devkey", "devsecret", 3600, clock);
        LiveSessionService service = new LiveSessionService(
                tokenService,
                "ws://localhost:7880",
                clock,
                new LiveTokenCache(clock));

        var session = service.create("My Pet Live", "host-1");

        assertThatThrownBy(() -> service.join(session.id(), "viewer-1", LiveRole.VIEWER))
                .isInstanceOf(IllegalStateException.class);
    }
}
