package com.mypet.server.feature.live.viewmodel;

import com.mypet.server.feature.live.model.LiveRole;
import jakarta.validation.constraints.NotBlank;

public record JoinLiveRequest(
        @NotBlank String userId,
        LiveRole role
) {
    public LiveRole resolvedRole() {
        return role == null ? LiveRole.VIEWER : role;
    }
}
