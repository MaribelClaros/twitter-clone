package com.twitterclone.comment;

import com.twitterclone.common.pagination.Cursor;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Comments with SQL and no entity, like follows and likes. The list query is composed with %s, always filled with a
 * constant of this class and never with request input, which is bound as parameters.
 */
@Repository
class CommentRepository {

    // Matches the order of comments_tweet_created_at_idx, so PostgreSQL seeks straight to the cursor
    private static final String AFTER_CURSOR = "AND (c.created_at, c.id) > (:createdAt, :id)";

    private static final String PAGE = """
            SELECT c.id, c.content, c.created_at, u.username, u.display_name
            FROM comments c
            JOIN users u ON u.id = c.author_id
            WHERE c.tweet_id = :tweetId
              %s
            ORDER BY c.created_at, c.id
            LIMIT :limit
            """;

    private final JdbcClient jdbc;

    CommentRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Adds the comment and returns it with its author. Empty when the tweet does not exist, checked in the same
     * statement, so a tweet deleted at the same moment cannot end up with a comment.
     */
    Optional<CommentResponse> create(UUID tweetId, UUID authorId, String content) {
        return jdbc.sql("""
                        WITH inserted AS (
                            INSERT INTO comments (tweet_id, author_id, content)
                            SELECT t.id, :authorId, :content FROM tweets t WHERE t.id = :tweetId
                            RETURNING id, author_id, content, created_at
                        )
                        SELECT i.id, i.content, i.created_at, u.username, u.display_name
                        FROM inserted i
                        JOIN users u ON u.id = i.author_id
                        """)
                .param("tweetId", tweetId)
                .param("authorId", authorId)
                .param("content", content)
                .query(CommentRepository::toResponse)
                .optional();
    }

    /** Up to {@code limit} comments of the tweet, oldest first, after the cursor when there is one. */
    List<CommentResponse> findPage(UUID tweetId, Cursor after, int limit) {
        JdbcClient.StatementSpec statement = jdbc.sql(PAGE.formatted(after == null ? "" : AFTER_CURSOR))
                .param("tweetId", tweetId)
                .param("limit", limit);
        if (after != null) {
            statement = statement
                    .param("createdAt", after.createdAt().atOffset(ZoneOffset.UTC))
                    .param("id", after.id());
        }
        return statement.query(CommentRepository::toResponse).list();
    }

    boolean tweetExists(UUID tweetId) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM tweets WHERE id = :tweetId)")
                .param("tweetId", tweetId)
                .query(Boolean.class)
                .single();
    }

    Optional<UUID> findAuthorId(UUID commentId) {
        return jdbc.sql("SELECT author_id FROM comments WHERE id = :commentId")
                .param("commentId", commentId)
                .query(UUID.class)
                .optional();
    }

    void delete(UUID commentId) {
        jdbc.sql("DELETE FROM comments WHERE id = :commentId")
                .param("commentId", commentId)
                .update();
    }

    private static CommentResponse toResponse(ResultSet rs, int rowNum) throws SQLException {
        return new CommentResponse(
                rs.getObject("id", UUID.class),
                rs.getString("content"),
                rs.getObject("created_at", OffsetDateTime.class).toInstant(),
                new CommentResponse.Author(rs.getString("username"), rs.getString("display_name")));
    }
}
