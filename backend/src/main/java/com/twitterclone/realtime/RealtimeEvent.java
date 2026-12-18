package com.twitterclone.realtime;

import java.util.Optional;
import java.util.UUID;

/**
 * Something that happened which connected users may want to know about right away. Events only say what kind of thing
 * changed and for whom. Clients then load the data through the regular endpoints, which check permissions, so an event
 * never carries content.
 */
public sealed interface RealtimeEvent {

    /** The recipient has a new notification. */
    record NotificationCreated(UUID recipientId) implements RealtimeEvent {}

    /** The author posted, so the users following them have new tweets in their timeline. */
    record TweetPosted(UUID authorId) implements RealtimeEvent {}

    /** Short text for a PostgreSQL notification, well under its 8000 byte limit. */
    default String encode() {
        return switch (this) {
            case NotificationCreated event -> "notification:" + event.recipientId();
            case TweetPosted event -> "tweet:" + event.authorId();
        };
    }

    /** Empty for anything this class did not encode, which is then ignored. */
    static Optional<RealtimeEvent> decode(String payload) {
        int separator = payload.indexOf(':');
        if (separator < 0) {
            return Optional.empty();
        }
        UUID id;
        try {
            id = UUID.fromString(payload.substring(separator + 1));
        } catch (IllegalArgumentException ex) {
            return Optional.empty();
        }
        return switch (payload.substring(0, separator)) {
            case "notification" -> Optional.of(new NotificationCreated(id));
            case "tweet" -> Optional.of(new TweetPosted(id));
            default -> Optional.empty();
        };
    }
}
