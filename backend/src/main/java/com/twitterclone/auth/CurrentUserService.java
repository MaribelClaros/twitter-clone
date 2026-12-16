package com.twitterclone.auth;

import com.twitterclone.user.UserRepository;
import java.util.UUID;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class CurrentUserService {

    private final UserRepository userRepository;

    CurrentUserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    /** The account of the session's user. Fails as unauthenticated if the account no longer exists. */
    @Transactional(readOnly = true)
    CurrentUserResponse get(UUID userId) {
        return userRepository
                .findById(userId)
                .map(CurrentUserResponse::from)
                .orElseThrow(() -> new InsufficientAuthenticationException("The session's user no longer exists"));
    }
}
