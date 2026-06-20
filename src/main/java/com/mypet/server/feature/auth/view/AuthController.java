package com.mypet.server.feature.auth.view;

import com.mypet.server.feature.auth.model.AppUser;
import com.mypet.server.feature.auth.service.AccountLockService;
import com.mypet.server.feature.auth.service.AuthService;
import com.mypet.server.feature.auth.viewmodel.AuthResponse;
import com.mypet.server.feature.auth.viewmodel.LoginRequest;
import com.mypet.server.feature.auth.viewmodel.RegisterRequest;
import com.mypet.server.feature.auth.viewmodel.UserViewModel;
import jakarta.validation.Valid;
import java.security.Principal;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService authService;
    private final AccountLockService accountLockService;

    public AuthController(AuthService authService, AccountLockService accountLockService) {
        this.authService = authService;
        this.accountLockService = accountLockService;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse register(@Valid @RequestBody RegisterRequest request) {
        return authService.register(request);
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request.email(), request.password());
    }

    @GetMapping("/me")
    public UserViewModel me(Principal principal) {
        AppUser user = authService.requireUser(UUID.fromString(principal.getName()));
        return UserViewModel.from(user);
    }

    @PostMapping("/users/{userId}/lock")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void lockUser(@PathVariable UUID userId) {
        accountLockService.lock(userId);
    }

    @ExceptionHandler(BadCredentialsException.class)
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    public String badCredentials(BadCredentialsException exception) {
        return exception.getMessage();
    }

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public String conflict(IllegalArgumentException exception) {
        return exception.getMessage();
    }
}
