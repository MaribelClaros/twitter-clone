package com.twitterclone.auth;

import com.twitterclone.user.UserRepository;
import java.util.Locale;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Loads users by email for Spring Security's login. */
@Service
class AuthUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    AuthUserDetailsService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public AuthenticatedUser loadUserByUsername(String email) {
        return userRepository
                .findByEmail(email.toLowerCase(Locale.ROOT))
                .map(user -> new AuthenticatedUser(user.getId(), user.getEmail(), user.getPasswordHash()))
                .orElseThrow(() -> new UsernameNotFoundException("No user with that email"));
    }
}
