package com.mypet.server.feature.auth.viewmodel;

public record AuthResponse(
        String accessToken,
        UserViewModel user
) {
}
