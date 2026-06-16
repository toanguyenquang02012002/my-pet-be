package com.mypet.server.feature.live.viewmodel;

import jakarta.validation.constraints.NotBlank;

public record CreateLiveRequest(
        @NotBlank String title,
        @NotBlank String hostUserId
) {
}
