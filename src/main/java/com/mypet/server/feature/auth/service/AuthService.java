package com.mypet.server.feature.auth.service;

import com.mypet.server.feature.auth.model.AppUser;
import com.mypet.server.feature.auth.model.AppUserRole;
import com.mypet.server.feature.auth.repository.AppUserRepository;
import com.mypet.server.feature.auth.viewmodel.AuthResponse;
import com.mypet.server.feature.auth.viewmodel.RegisterRequest;
import com.mypet.server.feature.auth.viewmodel.UserViewModel;
import java.time.Clock;
import java.time.Instant;
import java.util.NoSuchElementException;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthService {
    private final AppUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AppJwtService jwtService;
    private final Clock clock;

    @Autowired
    public AuthService(AppUserRepository userRepository, PasswordEncoder passwordEncoder, AppJwtService jwtService) {
        this(userRepository, passwordEncoder, jwtService, Clock.systemUTC());
    }

    AuthService(
            AppUserRepository userRepository,
            PasswordEncoder passwordEncoder,
            AppJwtService jwtService,
            Clock clock) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.clock = clock;
    }

    public AuthResponse register(RegisterRequest request) {
        String email = normalizeEmail(request.email());
        if (userRepository.existsByEmail(email)) {
            throw new IllegalArgumentException("Email is already registered");
        }

        Instant now = clock.instant();
        AppUser user = new AppUser(
                UUID.randomUUID(),
                email,
                request.displayName().trim(),
                passwordEncoder.encode(request.password()),
                AppUserRole.USER,
                now);
        AppUser saved = userRepository.save(user);
        return authResponse(saved);
    }

    public AuthResponse login(String email, String password) {
        AppUser user = userRepository.findByEmail(normalizeEmail(email))
                .orElseThrow(() -> new BadCredentialsException("Invalid email or password"));
        if (!passwordEncoder.matches(password, user.passwordHash())) {
            throw new BadCredentialsException("Invalid email or password");
        }

        return authResponse(user);
    }

    public AppUser requireUser(UUID userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new NoSuchElementException("User not found"));
    }

    private AuthResponse authResponse(AppUser user) {
        return new AuthResponse(jwtService.createToken(user), UserViewModel.from(user));
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase();
    }
}
