package com.twitterclone.user;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface UserRepository extends JpaRepository<User, UUID> {

    /** Emails are stored in lowercase, so the argument must already be lowercase. */
    Optional<User> findByEmail(String email);

    /** Case-insensitive, matching the unique index on lower(username). */
    @Query("select u.id from User u where lower(u.username) = lower(:username)")
    Optional<UUID> findIdByUsername(String username);

    /** Case-insensitive, matching the unique index on lower(username). */
    @Query("select u from User u where lower(u.username) = lower(:username)")
    Optional<User> findByUsername(String username);
}
