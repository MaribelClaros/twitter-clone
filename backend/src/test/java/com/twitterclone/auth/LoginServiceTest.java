package com.twitterclone.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.twitterclone.common.ratelimit.RateLimitExceededException;
import java.time.Duration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.Authentication;

@ExtendWith(MockitoExtension.class)
class LoginServiceTest {

    private static final String CLIENT_IP = "10.0.0.1";
    private static final LoginRequest REQUEST = new LoginRequest("ana@example.com", "correct-horse");

    @Mock
    private AuthenticationManager authenticationManager;

    @Mock
    private AuthRateLimits rateLimits;

    private LoginService loginService;

    @BeforeEach
    void setUp() {
        loginService = new LoginService(authenticationManager, rateLimits);
    }

    @Test
    void checksLimitsBeforeAndClearsFailuresAfterSuccessfulLogin() {
        Authentication authenticated = new TestingAuthenticationToken("ana", null);
        when(authenticationManager.authenticate(any())).thenReturn(authenticated);

        assertThat(loginService.authenticate(REQUEST, CLIENT_IP)).isSameAs(authenticated);

        InOrder order = inOrder(rateLimits, authenticationManager);
        order.verify(rateLimits).beforeLogin(CLIENT_IP, "ana@example.com");
        order.verify(authenticationManager).authenticate(any());
        order.verify(rateLimits).loginSucceeded(CLIENT_IP, "ana@example.com");
    }

    @Test
    void recordsFailedLogin() {
        when(authenticationManager.authenticate(any())).thenThrow(new BadCredentialsException("bad"));

        assertThatThrownBy(() -> loginService.authenticate(REQUEST, CLIENT_IP))
                .isInstanceOf(BadCredentialsException.class);
        verify(rateLimits).loginFailed(CLIENT_IP, "ana@example.com");
        verify(rateLimits, never()).loginSucceeded(any(), any());
    }

    @Test
    void doesNotCheckCredentialsWhenRateLimited() {
        doThrow(new RateLimitExceededException(Duration.ofMinutes(1)))
                .when(rateLimits)
                .beforeLogin(CLIENT_IP, "ana@example.com");

        assertThatThrownBy(() -> loginService.authenticate(REQUEST, CLIENT_IP))
                .isInstanceOf(RateLimitExceededException.class);
        verifyNoInteractions(authenticationManager);
    }
}
