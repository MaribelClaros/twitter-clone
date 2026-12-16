package com.twitterclone.auth;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

@Service
class LoginService {

    private final AuthenticationManager authenticationManager;
    private final AuthRateLimits rateLimits;

    LoginService(AuthenticationManager authenticationManager, AuthRateLimits rateLimits) {
        this.authenticationManager = authenticationManager;
        this.rateLimits = rateLimits;
    }

    /** Checks the credentials, subject to the login rate limits. Fails with BadCredentialsException if wrong. */
    Authentication authenticate(LoginRequest request, String clientIp) {
        rateLimits.beforeLogin(clientIp, request.email());
        try {
            Authentication authentication = authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(request.email(), request.password()));
            rateLimits.loginSucceeded(clientIp, request.email());
            return authentication;
        } catch (BadCredentialsException ex) {
            rateLimits.loginFailed(clientIp, request.email());
            throw ex;
        }
    }
}
