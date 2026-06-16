package com.mypet.server.feature.live.viewmodel;

import jakarta.validation.constraints.NotBlank;

public record StartLiveRequest(
        @NotBlank String hostUserId
) {
}
