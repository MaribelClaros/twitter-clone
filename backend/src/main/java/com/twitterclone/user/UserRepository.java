package com.twitterclone.user;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, UUID> {

    /** Emails are stored in lowercase, so the argument must already be lowercase. */
    Optional<User> findByEmail(String email);
}
