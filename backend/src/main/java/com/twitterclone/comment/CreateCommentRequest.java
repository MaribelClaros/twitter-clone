package com.twitterclone.comment;

import com.twitterclone.common.validation.CodePointLength;
import jakarta.validation.constraints.NotBlank;

/** A comment follows the same rules as a tweet: up to 280 characters, counted as code points. */
public record CreateCommentRequest(
        @NotBlank
        @CodePointLength(max = CreateCommentRequest.CONTENT_MAX_LENGTH, message = "must be at most 280 characters")
        String content) {

    public static final int CONTENT_MAX_LENGTH = 280;

    /** Strips surrounding whitespace before validation, so the limits apply to what is actually stored. */
    public CreateCommentRequest {
        content = content == null ? null : content.strip();
    }
}
