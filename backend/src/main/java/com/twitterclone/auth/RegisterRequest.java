package com.twitterclone.auth;

import com.twitterclone.common.validation.CodePointLength;
import com.twitterclone.common.validation.MaxUtf8Bytes;
import com.twitterclone.user.User;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank @Email @Size(max = 254) String email,

        @NotNull @Pattern(regexp = User.USERNAME_PATTERN, message = "must be 3 to 15 letters, digits or underscores")
        String username,

        @NotBlank
        @CodePointLength(
                max = User.DISPLAY_NAME_MAX_LENGTH,
                message = "must be at most " + User.DISPLAY_NAME_MAX_LENGTH + " characters")
        String displayName,

        @NotNull
        @CodePointLength(min = 8, message = "must be at least 8 characters")
        @MaxUtf8Bytes(value = 72, message = "must be at most 72 bytes")
        String password) {

    @Override
    public String toString() {
        return "RegisterRequest[email=%s, username=%s, displayName=%s, password=****]"
                .formatted(email, username, displayName);
    }
}
