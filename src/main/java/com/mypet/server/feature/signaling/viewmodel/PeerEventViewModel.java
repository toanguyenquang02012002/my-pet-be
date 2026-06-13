package com.mypet.server.feature.signaling.viewmodel;

public record PeerEventViewModel(
        String roomId,
        String clientId,
        String role,
        int peerCount
) {
}
