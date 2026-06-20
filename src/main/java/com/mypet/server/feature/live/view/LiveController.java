package com.mypet.server.feature.live.view;

import com.mypet.server.feature.live.service.LiveSessionService;
import com.mypet.server.feature.live.viewmodel.CreateLiveRequest;
import com.mypet.server.feature.live.viewmodel.EndLiveRequest;
import com.mypet.server.feature.live.viewmodel.JoinLiveRequest;
import com.mypet.server.feature.live.viewmodel.LivePlaybackResponse;
import com.mypet.server.feature.live.viewmodel.LiveSessionViewModel;
import com.mypet.server.feature.live.viewmodel.LiveTokenResponse;
import com.mypet.server.feature.live.viewmodel.StartLiveRequest;
import jakarta.validation.Valid;
import jakarta.servlet.http.HttpServletRequest;
import java.security.Principal;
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
import com.mypet.server.feature.live.service.LiveRateLimitService;
import com.mypet.server.common.ratelimit.RateLimitExceededException;
import com.mypet.server.common.viewmodel.ErrorResponse;

@RestController
@RequestMapping("/api/lives")
public class LiveController {
    private final LiveSessionService liveSessionService;
    private final LiveEgressService liveEgressService;
    private final LiveRateLimitService rateLimitService;

    public LiveController(LiveSessionService liveSessionService, LiveEgressService liveEgressService,
            LiveRateLimitService rateLimitService) {
        this.liveSessionService = liveSessionService;
        this.liveEgressService = liveEgressService;
        this.rateLimitService = rateLimitService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public LiveSessionViewModel create(@Valid @RequestBody CreateLiveRequest request,
            HttpServletRequest servletRequest,
            Principal principal) {
        String userId = principal.getName();
        rateLimitService.checkCreate(clientIp(servletRequest), userId);
        return LiveSessionViewModel.from(liveSessionService.create(request.title(), userId));
    }

    @GetMapping("/{liveId}")
    public LiveSessionViewModel get(@PathVariable String liveId) {
        return LiveSessionViewModel.from(liveSessionService.find(liveId));
    }

    @PostMapping("/current/join")
    public LiveTokenResponse joinCurrent(@Valid @RequestBody JoinLiveRequest request,
            HttpServletRequest servletRequest,
            Principal principal) {
        String userId = principal.getName();
        rateLimitService.checkJoin(clientIp(servletRequest), "current", userId);
        return liveSessionService.joinCurrent(userId, request.resolvedRole());
    }

    @PostMapping("/{liveId}/start")
    public LiveTokenResponse start(
            @PathVariable String liveId,
            @Valid @RequestBody StartLiveRequest request,
            HttpServletRequest servletRequest,
            Principal principal) {
        String userId = principal.getName();
        rateLimitService.checkStart(clientIp(servletRequest), liveId, userId);
        return liveSessionService.start(liveId, userId);
    }

    @PostMapping("/{liveId}/join")
    public LiveTokenResponse join(
            @PathVariable String liveId,
            @Valid @RequestBody JoinLiveRequest request,
            HttpServletRequest servletRequest,
            Principal principal) {
        String userId = principal.getName();
        rateLimitService.checkJoin(clientIp(servletRequest), liveId, userId);
        return liveSessionService.join(liveId, userId, request.resolvedRole());
    }

    @PostMapping("/{liveId}/end")
    public LiveSessionViewModel end(
            @PathVariable String liveId,
            @Valid @RequestBody EndLiveRequest request,
            Principal principal) {
        return LiveSessionViewModel.from(liveSessionService.end(liveId, principal.getName()));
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
    public LivePlaybackResponse startEgress(
            @PathVariable String liveId,
            HttpServletRequest servletRequest) {
        rateLimitService.checkEgressStart(clientIp(servletRequest), liveId);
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

    private String clientIp(HttpServletRequest request) {
        String forwardedFor = request.getHeader("X-Forwarded-For");
        if (forwardedFor != null && !forwardedFor.isBlank()) {
            return forwardedFor.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

    @ExceptionHandler(RateLimitExceededException.class)
    @ResponseStatus(HttpStatus.TOO_MANY_REQUESTS)
    public ErrorResponse rateLimited(RateLimitExceededException exception) {
        return new ErrorResponse(
                "rate_limited",
                exception.getMessage(),
                exception.retryAfterSeconds());
    }
}
