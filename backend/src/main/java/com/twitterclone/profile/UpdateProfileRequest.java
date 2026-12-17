package com.twitterclone.profile;

import com.twitterclone.common.validation.CodePointLength;
import com.twitterclone.user.User;

/**
 * A partial update: a field left out or null keeps its current value. An empty bio clears it. Surrounding whitespace
 * is stripped before validation, so the limits apply to what is actually stored and a blank display name is rejected.
 */
public record UpdateProfileRequest(
        @CodePointLength(
                min = 1,
                max = User.DISPLAY_NAME_MAX_LENGTH,
                message = "must be 1 to " + User.DISPLAY_NAME_MAX_LENGTH + " characters")
        String displayName,

        @CodePointLength(max = User.BIO_MAX_LENGTH, message = "must be at most " + User.BIO_MAX_LENGTH + " characters")
        String bio) {

    public UpdateProfileRequest {
        displayName = displayName == null ? null : displayName.strip();
        bio = bio == null ? null : bio.strip();
    }
}
