package com.mypet.server.feature.stream.viewmodel;

public record StreamStatsViewModel(
        String roomId,
        long publishers,
        long subscribers,
        int peers,
        long receivedFrames,
        long receivedBytes
) {
}
