package com.mypet.server.feature.live.viewmodel;

import com.mypet.server.feature.live.model.LiveRole;

public record JoinLiveRequest(
        String userId,
        LiveRole role
) {
    public LiveRole resolvedRole() {
        return role == null ? LiveRole.VIEWER : role;
    }
}
