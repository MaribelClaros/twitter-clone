package com.twitterclone.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.twitterclone.common.ratelimit.RateLimitExceededException;
import com.twitterclone.user.EmailAlreadyTakenException;
import com.twitterclone.user.User;
import com.twitterclone.user.UserRepository;
import com.twitterclone.user.UsernameAlreadyTakenException;
import java.sql.SQLException;
import java.time.Duration;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class RegistrationServiceTest {

    private static final String CLIENT_IP = "10.0.0.1";

    private static final RegisterRequest REQUEST =
            new RegisterRequest("ana@example.com", "ana", "Ana", "plain-password");

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private AuthRateLimits rateLimits;

    private RegistrationService registrationService;

    @BeforeEach
    void setUp() {
        registrationService = new RegistrationService(userRepository, passwordEncoder, rateLimits);
    }

    @Test
    void storesHashedPasswordNeverThePlainOne() {
        when(passwordEncoder.encode("plain-password")).thenReturn("hashed-password");
        when(userRepository.saveAndFlush(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        registrationService.register(REQUEST, CLIENT_IP);

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userRepository).saveAndFlush(saved.capture());
        assertThat(saved.getValue().getPasswordHash()).isEqualTo("hashed-password");
    }

    @Test
    void returnsTheCreatedAccount() {
        when(passwordEncoder.encode(any())).thenReturn("hashed-password");
        when(userRepository.saveAndFlush(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        CurrentUserResponse response = registrationService.register(REQUEST, CLIENT_IP);

        assertThat(response.email()).isEqualTo("ana@example.com");
        assertThat(response.username()).isEqualTo("ana");
        assertThat(response.displayName()).isEqualTo("Ana");
        assertThat(response.bio()).isEmpty();
    }

    @Test
    void translatesDuplicateEmailIntoConflict() {
        givenSaveViolates("users_email_key");

        assertThatThrownBy(() -> registrationService.register(REQUEST, CLIENT_IP))
                .isInstanceOf(EmailAlreadyTakenException.class);
    }

    @Test
    void translatesDuplicateUsernameIntoConflict() {
        givenSaveViolates("users_username_lower_key");

        assertThatThrownBy(() -> registrationService.register(REQUEST, CLIENT_IP))
                .isInstanceOf(UsernameAlreadyTakenException.class);
    }

    @Test
    void rethrowsOtherIntegrityViolations() {
        DataIntegrityViolationException other = givenSaveViolates("users_bio_length");

        assertThatThrownBy(() -> registrationService.register(REQUEST, CLIENT_IP))
                .isSameAs(other);
    }

    @Test
    void doesNotRegisterWhenRateLimited() {
        doThrow(new RateLimitExceededException(Duration.ofMinutes(5)))
                .when(rateLimits)
                .beforeRegistration(CLIENT_IP);

        assertThatThrownBy(() -> registrationService.register(REQUEST, CLIENT_IP))
                .isInstanceOf(RateLimitExceededException.class);
        verifyNoInteractions(userRepository, passwordEncoder);
    }

    private DataIntegrityViolationException givenSaveViolates(String constraint) {
        when(passwordEncoder.encode(any())).thenReturn("hashed-password");
        DataIntegrityViolationException exception = new DataIntegrityViolationException(
                "could not execute statement",
                new ConstraintViolationException("violation", new SQLException(), constraint));
        when(userRepository.saveAndFlush(any(User.class))).thenThrow(exception);
        return exception;
    }
}
