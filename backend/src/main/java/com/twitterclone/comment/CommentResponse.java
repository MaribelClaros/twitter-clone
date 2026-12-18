package com.twitterclone.comment;

import java.time.Instant;
import java.util.UUID;

public record CommentResponse(UUID id, String content, Instant createdAt, Author author) {

    public record Author(String username, String displayName) {}
}
