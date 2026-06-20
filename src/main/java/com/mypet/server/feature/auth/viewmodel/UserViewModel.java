package com.mypet.server.feature.auth.viewmodel;

import com.mypet.server.feature.auth.model.AppUser;
import com.mypet.server.feature.auth.model.AppUserRole;
import java.time.Instant;
import java.util.UUID;

public record UserViewModel(
        UUID id,
        String email,
        String displayName,
        AppUserRole role,
        Instant createdAt
) {
    public static UserViewModel from(AppUser user) {
        return new UserViewModel(
                user.id(),
                user.email(),
                user.displayName(),
                user.role(),
                user.createdAt());
    }
}
