package com.mypet.server.feature.live.viewmodel;

public record LivePlaybackResponse(
        String liveId,
        String egressId,
        String playlistUrl,
        String livePlaylistUrl,
        String status) {
}