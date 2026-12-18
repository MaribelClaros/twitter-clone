package com.twitterclone.notification;

import java.time.Instant;
import java.util.UUID;

/**
 * A notification as the recipient sees it. {@code type} is {@code follow} or {@code like}. {@code tweet} is only set
 * for likes and has the liked tweet's text, so the list can show which one without another request.
 */
public record NotificationResponse(
        UUID id, String type, Actor actor, LikedTweet tweet, Instant createdAt, boolean read) {

    public record Actor(String username, String displayName) {}

    public record LikedTweet(UUID id, String content) {}
}
