package com.twitterclone.tweet;

import com.twitterclone.common.validation.CodePointLength;
import jakarta.validation.constraints.NotBlank;

public record CreateTweetRequest(
        @NotBlank @CodePointLength(max = Tweet.CONTENT_MAX_LENGTH, message = "must be at most 280 characters")
        String content) {

    /** Strips surrounding whitespace before validation, so the limits apply to what is actually stored. */
    public CreateTweetRequest {
        content = content == null ? null : content.strip();
    }
}
