package com.mypet.server.feature.live.viewmodel;

import com.mypet.server.feature.live.model.LiveRole;
import com.mypet.server.feature.live.model.LiveStatus;

public record LiveTokenResponse(
        String liveId,
        String room,
        String url,
        String token,
        LiveRole role,
        boolean canPublish,
        boolean canSubscribe,
        LiveStatus status
) {
}
