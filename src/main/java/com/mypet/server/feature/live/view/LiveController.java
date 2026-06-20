package com.mypet.server.feature.live.view;

import com.mypet.server.feature.live.service.LiveSessionService;
import com.mypet.server.feature.live.viewmodel.CreateLiveRequest;
import com.mypet.server.feature.live.viewmodel.EndLiveRequest;
import com.mypet.server.feature.live.viewmodel.JoinLiveRequest;
import com.mypet.server.feature.live.viewmodel.LiveSessionViewModel;
import com.mypet.server.feature.live.viewmodel.LiveTokenResponse;
import com.mypet.server.feature.live.viewmodel.StartLiveRequest;
import jakarta.validation.Valid;
import java.util.NoSuchElementException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import com.mypet.server.feature.live.service.LiveEgressService;
import com.mypet.server.feature.live.viewmodel.LivePlaybackResponse;

@RestController
@RequestMapping("/api/lives")
public class LiveController {
    private final LiveSessionService liveSessionService;
    private final LiveEgressService liveEgressService;

    public LiveController(LiveSessionService liveSessionService, LiveEgressService liveEgressService) {
        this.liveSessionService = liveSessionService;
        this.liveEgressService = liveEgressService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public LiveSessionViewModel create(@Valid @RequestBody CreateLiveRequest request) {
        return LiveSessionViewModel.from(liveSessionService.create(request.title(), request.hostUserId()));
    }

    @GetMapping("/{liveId}")
    public LiveSessionViewModel get(@PathVariable String liveId) {
        return LiveSessionViewModel.from(liveSessionService.find(liveId));
    }

    @PostMapping("/current/join")
    public LiveTokenResponse joinCurrent(@Valid @RequestBody JoinLiveRequest request) {
        return liveSessionService.joinCurrent(request.userId(), request.resolvedRole());
    }

    @PostMapping("/{liveId}/start")
    public LiveTokenResponse start(
            @PathVariable String liveId,
            @Valid @RequestBody StartLiveRequest request) {
        return liveSessionService.start(liveId, request.hostUserId());
    }

    @PostMapping("/{liveId}/join")
    public LiveTokenResponse join(
            @PathVariable String liveId,
            @Valid @RequestBody JoinLiveRequest request) {
        return liveSessionService.join(liveId, request.userId(), request.resolvedRole());
    }

    @PostMapping("/{liveId}/end")
    public LiveSessionViewModel end(
            @PathVariable String liveId,
            @Valid @RequestBody EndLiveRequest request) {
        return LiveSessionViewModel.from(liveSessionService.end(liveId, request.hostUserId()));
    }

    @ExceptionHandler(NoSuchElementException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public String notFound(NoSuchElementException exception) {
        return exception.getMessage();
    }

    @ExceptionHandler({ IllegalArgumentException.class, IllegalStateException.class })
    @ResponseStatus(HttpStatus.CONFLICT)
    public String conflict(RuntimeException exception) {
        return exception.getMessage();
    }

    @PostMapping("/{liveId}/egress/start")
    public LivePlaybackResponse startEgress(@PathVariable String liveId) {
        return liveEgressService.startRecording(liveId);
    }

    @PostMapping("/{liveId}/egress/stop")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void stopEgress(@PathVariable String liveId) {
        liveEgressService.stop(liveId);
    }

    @GetMapping("/{liveId}/playback")
    public LivePlaybackResponse playback(@PathVariable String liveId) {
        return liveEgressService.get(liveId);
    }
}
