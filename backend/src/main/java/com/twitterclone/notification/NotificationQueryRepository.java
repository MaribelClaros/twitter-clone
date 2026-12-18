package com.twitterclone.notification;

import com.twitterclone.common.pagination.Cursor;
import com.twitterclone.notification.NotificationResponse.Actor;
import com.twitterclone.notification.NotificationResponse.Excerpt;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Reads and marks a user's notifications. The list query is composed with %s, always filled with a constant of this
 * class and never with request input, which is bound as parameters.
 */
@Repository
class NotificationQueryRepository {

    /** Counting stops here, so the cost stays the same however many are unread. */
    static final int UNREAD_COUNT_CAP = 100;

    // Matches the order of notifications_recipient_created_at_idx, so PostgreSQL seeks straight to the cursor
    private static final String AFTER_CURSOR = "AND (n.created_at, n.id) < (:createdAt, :id)";

    private static final String PAGE = """
            SELECT n.id, n.type, n.created_at, n.read_at IS NOT NULL AS read,
                   a.username, a.display_name, t.id AS tweet_id, t.content AS tweet_content,
                   c.id AS comment_id, c.content AS comment_content
            FROM notifications n
            JOIN users a ON a.id = n.actor_id
            LEFT JOIN tweets t ON t.id = n.tweet_id
            LEFT JOIN comments c ON c.id = n.comment_id
            WHERE n.recipient_id = :recipientId
              %s
            ORDER BY n.created_at DESC, n.id DESC
            LIMIT :limit
            """;

    private final JdbcClient jdbc;

    NotificationQueryRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Up to {@code limit} notifications of the recipient, newest first, after the cursor when there is one. */
    List<NotificationResponse> findPage(UUID recipientId, Cursor after, int limit) {
        JdbcClient.StatementSpec statement = jdbc.sql(PAGE.formatted(after == null ? "" : AFTER_CURSOR))
                .param("recipientId", recipientId)
                .param("limit", limit);
        if (after != null) {
            statement = statement
                    .param("createdAt", after.createdAt().atOffset(ZoneOffset.UTC))
                    .param("id", after.id());
        }
        return statement.query(NotificationQueryRepository::toResponse).list();
    }

    int countUnread(UUID recipientId) {
        return jdbc.sql("""
                        SELECT count(*) FROM (
                            SELECT 1 FROM notifications
                            WHERE recipient_id = :recipientId AND read_at IS NULL
                            LIMIT :cap
                        ) unread
                        """)
                .param("recipientId", recipientId)
                .param("cap", UNREAD_COUNT_CAP)
                .query(Integer.class)
                .single();
    }

    /**
     * Marks the given notification and every older one of the recipient as read. Does nothing when the id is not
     * one of the recipient's, so nobody can touch another user's notifications.
     */
    void markReadUpTo(UUID recipientId, UUID upToId) {
        jdbc.sql("""
                        UPDATE notifications n
                        SET read_at = now()
                        FROM notifications last
                        WHERE last.id = :upToId
                          AND last.recipient_id = :recipientId
                          AND n.recipient_id = :recipientId
                          AND n.read_at IS NULL
                          AND (n.created_at, n.id) <= (last.created_at, last.id)
                        """).param("recipientId", recipientId).param("upToId", upToId).update();
    }

    private static NotificationResponse toResponse(ResultSet rs, int rowNum) throws SQLException {
        UUID tweetId = rs.getObject("tweet_id", UUID.class);
        UUID commentId = rs.getObject("comment_id", UUID.class);
        return new NotificationResponse(
                rs.getObject("id", UUID.class),
                rs.getString("type"),
                new Actor(rs.getString("username"), rs.getString("display_name")),
                tweetId == null ? null : new Excerpt(tweetId, rs.getString("tweet_content")),
                commentId == null ? null : new Excerpt(commentId, rs.getString("comment_content")),
                rs.getObject("created_at", OffsetDateTime.class).toInstant(),
                rs.getBoolean("read"));
    }
}
