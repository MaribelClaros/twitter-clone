package com.twitterclone.auth;

import com.twitterclone.user.EmailAlreadyTakenException;
import com.twitterclone.user.User;
import com.twitterclone.user.UserRepository;
import com.twitterclone.user.UsernameAlreadyTakenException;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RegistrationService {

    private static final String EMAIL_UNIQUE_CONSTRAINT = "users_email_key";
    private static final String USERNAME_UNIQUE_CONSTRAINT = "users_username_lower_key";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthRateLimits rateLimits;

    RegistrationService(UserRepository userRepository, PasswordEncoder passwordEncoder, AuthRateLimits rateLimits) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.rateLimits = rateLimits;
    }

    /**
     * Creates the account. Uniqueness is left to the database instead of checking first, so two concurrent
     * registrations with the same email or username cannot both succeed.
     */
    @Transactional
    public CurrentUserResponse register(RegisterRequest request, String clientIp) {
        rateLimits.beforeRegistration(clientIp);
        User user = new User(
                request.email(), request.username(), request.displayName(), passwordEncoder.encode(request.password()));
        try {
            return CurrentUserResponse.from(userRepository.saveAndFlush(user));
        } catch (DataIntegrityViolationException ex) {
            throw translateUniqueViolation(ex);
        }
    }

    private static RuntimeException translateUniqueViolation(DataIntegrityViolationException ex) {
        if (ex.getCause() instanceof ConstraintViolationException violation) {
            String constraint = violation.getConstraintName();
            if (EMAIL_UNIQUE_CONSTRAINT.equals(constraint)) {
                return new EmailAlreadyTakenException();
            }
            if (USERNAME_UNIQUE_CONSTRAINT.equals(constraint)) {
                return new UsernameAlreadyTakenException();
            }
        }
        return ex;
    }
}
