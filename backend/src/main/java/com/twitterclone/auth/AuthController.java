package com.twitterclone.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Logout is handled by Spring Security's logout filter, configured in {@link SecurityConfig}. */
@RestController
@RequestMapping("/api/auth")
class AuthController {

    private final RegistrationService registrationService;
    private final CurrentUserService currentUserService;
    private final AuthenticationManager authenticationManager;
    private final SessionLogin sessionLogin;

    AuthController(
            RegistrationService registrationService,
            CurrentUserService currentUserService,
            AuthenticationManager authenticationManager,
            SessionLogin sessionLogin) {
        this.registrationService = registrationService;
        this.currentUserService = currentUserService;
        this.authenticationManager = authenticationManager;
        this.sessionLogin = sessionLogin;
    }

    // Loading the token makes Spring Security write the XSRF-TOKEN cookie
    @GetMapping("/csrf")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void csrf(CsrfToken csrfToken) {
        csrfToken.getToken();
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    CurrentUserResponse register(
            @Valid @RequestBody RegisterRequest body, HttpServletRequest request, HttpServletResponse response) {
        CurrentUserResponse user = registrationService.register(body);
        sessionLogin.start(user, request, response);
        return user;
    }

    @PostMapping("/login")
    CurrentUserResponse login(
            @Valid @RequestBody LoginRequest body, HttpServletRequest request, HttpServletResponse response) {
        Authentication authentication = authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(body.email(), body.password()));
        sessionLogin.start(authentication, request, response);
        return currentUserService.get(((AuthenticatedUser) authentication.getPrincipal()).id());
    }

    @GetMapping("/me")
    CurrentUserResponse me(@AuthenticationPrincipal AuthenticatedUser user) {
        return currentUserService.get(user.id());
    }
}
