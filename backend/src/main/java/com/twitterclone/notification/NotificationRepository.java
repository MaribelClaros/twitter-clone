package com.twitterclone.notification;

import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Writes notifications with SQL, since each is a single insert that must not repeat. */
@Repository
class NotificationRepository {

    private final JdbcClient jdbc;

    NotificationRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** True only if this created the notification, so a repeated follow never notifies twice. */
    boolean recordFollow(UUID actorId, UUID recipientId) {
        return jdbc.sql("""
                        INSERT INTO notifications (recipient_id, actor_id, type)
                        VALUES (:recipientId, :actorId, 'follow')
                        ON CONFLICT ON CONSTRAINT notifications_once DO NOTHING
                        """)
                        .param("recipientId", recipientId)
                        .param("actorId", actorId)
                        .update()
                > 0;
    }

    /**
     * Notifies the tweet's author about a new comment on it. Returns the author, or empty when the commenter is the
     * author. Every comment is new, so it never conflicts with an earlier one.
     */
    Optional<UUID> recordComment(UUID actorId, UUID commentId) {
        return jdbc.sql("""
                        INSERT INTO notifications (recipient_id, actor_id, type, tweet_id, comment_id)
                        SELECT t.author_id, :actorId, 'comment', t.id, c.id
                        FROM comments c
                        JOIN tweets t ON t.id = c.tweet_id
                        WHERE c.id = :commentId AND t.author_id <> :actorId
                        RETURNING recipient_id
                        """)
                .param("actorId", actorId)
                .param("commentId", commentId)
                .query(UUID.class)
                .optional();
    }

    /**
     * Notifies the tweet's author. Returns the author only if this created the notification. Nothing happens when the
     * actor is the author, the tweet does not exist, or it was already notified.
     */
    Optional<UUID> recordLike(UUID actorId, UUID tweetId) {
        return jdbc.sql("""
                        INSERT INTO notifications (recipient_id, actor_id, type, tweet_id)
                        SELECT t.author_id, :actorId, 'like', t.id
                        FROM tweets t
                        WHERE t.id = :tweetId AND t.author_id <> :actorId
                        ON CONFLICT ON CONSTRAINT notifications_once DO NOTHING
                        RETURNING recipient_id
                        """)
                .param("actorId", actorId)
                .param("tweetId", tweetId)
                .query(UUID.class)
                .optional();
    }
}
