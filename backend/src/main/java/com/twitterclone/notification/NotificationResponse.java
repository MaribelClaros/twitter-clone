package com.twitterclone.notification;

import java.time.Instant;
import java.util.UUID;

/**
 * A notification as the recipient sees it. {@code type} is {@code follow}, {@code like} or {@code comment}. {@code
 * tweet} is set for likes and comments, and {@code comment} only for comments. Both carry their text, so the list can
 * show them without another request.
 */
public record NotificationResponse(
        UUID id, String type, Actor actor, Excerpt tweet, Excerpt comment, Instant createdAt, boolean read) {

    public record Actor(String username, String displayName) {}

    /** A tweet or a comment, with its id and text. */
    public record Excerpt(UUID id, String content) {}
}
