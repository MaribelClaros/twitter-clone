package com.twitterclone.auth;

import com.twitterclone.user.User;
import java.util.UUID;

/** The authenticated user's own account. Includes the email, so it must never describe another user. */
public record CurrentUserResponse(UUID id, String email, String username, String displayName, String bio) {

    static CurrentUserResponse from(User user) {
        return new CurrentUserResponse(
                user.getId(), user.getEmail(), user.getUsername(), user.getDisplayName(), user.getBio());
    }
}
