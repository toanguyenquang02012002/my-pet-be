package com.mypet.server.feature.live.service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import com.fasterxml.jackson.databind.JsonNode;
import com.mypet.server.feature.live.model.LiveSession;
import com.mypet.server.feature.live.model.LiveStatus;
import com.mypet.server.feature.live.viewmodel.LivePlaybackResponse;

@Service
public class LiveEgressService {
    private final LiveSessionService liveSessionService;
    private final LiveKitTokenService tokenService;
    private final RestClient restClient;
    private final String publicBaseUrl;
    private final Map<String, LivePlaybackResponse> playbacks = new ConcurrentHashMap<>();

    public LiveEgressService(
            LiveSessionService liveSessionService,
            LiveKitTokenService tokenService,
            @Value("${mypet.livekit.http-url:http://localhost:7880}") String liveKitHttpUrl,
            @Value("${mypet.public-base-url:http://127.0.0.1:8080}") String publicBaseUrl) {
        this.liveSessionService = liveSessionService;
        this.tokenService = tokenService;
        this.restClient = RestClient.builder().baseUrl(liveKitHttpUrl).build();
        this.publicBaseUrl = publicBaseUrl;
    }

    public LivePlaybackResponse startRecording(String liveId) {
        LivePlaybackResponse existing = playbacks.get(liveId);
        if (existing != null && existing.egressId() != null && !existing.egressId().isBlank()) {
            return existing;
        }

        LiveSession session = liveSessionService.find(liveId);
        String prefix = "/out/lives/" + liveId + "/segment";
        String playlistUrl = publicBaseUrl + "/playback/lives/" + liveId + "/index.m3u8";
        String livePlaylistUrl = publicBaseUrl + "/playback/lives/" + liveId + "/live.m3u8";

        Map<String, Object> body = Map.of(
                "room_name", session.roomName(),
                "layout", "speaker",
                "preset", "H264_720P_30",
                "segments", Map.of(
                        "protocol", "HLS_PROTOCOL",
                        "filename_prefix", prefix,
                        "playlist_name", "/out/lives/" + liveId + "/index.m3u8",
                        "live_playlist_name", "/out/lives/" + liveId + "/live.m3u8",
                        "segment_duration", 4));

        JsonNode response = restClient.post()
                .uri("/twirp/livekit.Egress/StartRoomCompositeEgress")
                .header("Authorization", "Bearer " + tokenService.egressToken(session.roomName()))
                .body(body)
                .retrieve()
                .body(JsonNode.class);

        String egressId = response.path("egress_id").asText();

        LivePlaybackResponse playback = new LivePlaybackResponse(
                liveId,
                egressId,
                playlistUrl,
                livePlaylistUrl,
                response.path("status").asText());
        playbacks.put(liveId, playback);
        return playback;
    }

    public LivePlaybackResponse get(String liveId) {
        return playbacks.get(liveId);
    }

    public void stop(String liveId) {
        LivePlaybackResponse playback = playbacks.get(liveId);
        if (playback == null || playback.egressId() == null || playback.egressId().isBlank()) {
            return;
        }

        restClient.post()
                .uri("/twirp/livekit.Egress/StopEgress")
                .header("Authorization", "Bearer " + tokenService.egressToken(""))
                .body(Map.of("egress_id", playback.egressId()))
                .retrieve()
                .toBodilessEntity();
        playbacks.remove(liveId);
    }
}
