package com.twitterclone.tweet;

import com.twitterclone.common.pagination.Cursor;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.core.simple.JdbcClient.StatementSpec;
import org.springframework.stereotype.Repository;

/**
 * List reads projected straight to DTOs in a single query, without loading entities. Every list is ordered newest
 * first by creation time and id, and continues after a cursor when there is one. The queries are composed with %s,
 * always filled with constants of this class and never with request input, which is bound as parameters.
 */
@Repository
public class TweetQueryRepository {

    // Row comparison matches the index order (author_id, created_at DESC, id DESC), so PostgreSQL seeks straight to the
    // cursor instead of skipping rows like OFFSET would
    private static final String AFTER_CURSOR = "AND (t.created_at, t.id) < (:createdAt, :id)";

    private static final String BY_AUTHOR = """
            SELECT t.id, t.content, t.created_at, u.username, u.display_name
            FROM tweets t
            JOIN users u ON u.id = t.author_id
            WHERE t.author_id = :authorId
              %s
            ORDER BY t.created_at DESC, t.id DESC
            LIMIT :limit
            """;

    // The newest tweets of each author are read from the index, at most one page per author, and only those are merged.
    // Filtering the whole tweets table by author would read every tweet of every followed author on each load.
    // The user cannot follow themself, so UNION ALL never lists an author twice.
    private static final String TIMELINE = """
            SELECT latest.id, latest.content, latest.created_at, u.username, u.display_name
            FROM (
                SELECT :userId AS author_id
                UNION ALL
                SELECT followee_id FROM follows WHERE follower_id = :userId
            ) authors
            CROSS JOIN LATERAL (
                SELECT t.id, t.author_id, t.content, t.created_at
                FROM tweets t
                WHERE t.author_id = authors.author_id
                  %s
                ORDER BY t.created_at DESC, t.id DESC
                LIMIT :limit
            ) latest
            JOIN users u ON u.id = latest.author_id
            ORDER BY latest.created_at DESC, latest.id DESC
            LIMIT :limit
            """;

    private static final String BY_ID = """
            SELECT t.id, t.content, t.created_at, u.username, u.display_name
            FROM tweets t
            JOIN users u ON u.id = t.author_id
            WHERE t.id = :tweetId
            """;

    // Wraps a page of tweets with their like state and comment count. Counting outside the page query guarantees it
    // runs once per returned tweet, never for the rows the page query discards.
    private static final String WITH_COUNTS = """
            SELECT page.id, page.content, page.created_at, page.username, page.display_name,
                   (SELECT count(*) FROM likes l WHERE l.tweet_id = page.id) AS like_count,
                   (SELECT count(*) FROM comments c WHERE c.tweet_id = page.id) AS comment_count,
                   EXISTS (SELECT 1 FROM likes l WHERE l.tweet_id = page.id AND l.user_id = :viewerId) AS liked_by_me
            FROM (%s) page
            ORDER BY page.created_at DESC, page.id DESC
            """;

    private final JdbcClient jdbc;

    public TweetQueryRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Up to {@code limit} tweets of the author, with the like state for the viewer. */
    public List<TweetResponse> findByAuthor(UUID authorId, UUID viewerId, Cursor after, int limit) {
        return query(BY_AUTHOR, viewerId, after, limit)
                .param("authorId", authorId)
                .query(TweetQueryRepository::toResponse)
                .list();
    }

    /** Up to {@code limit} tweets of the user and of the users they follow, with the like state for the user. */
    public List<TweetResponse> findTimeline(UUID userId, Cursor after, int limit) {
        return query(TIMELINE, userId, after, limit)
                .param("userId", userId)
                .query(TweetQueryRepository::toResponse)
                .list();
    }

    /** One tweet with the like state for the viewer and its comment count. */
    public Optional<TweetResponse> findById(UUID tweetId, UUID viewerId) {
        return jdbc.sql(WITH_COUNTS.formatted(BY_ID))
                .param("tweetId", tweetId)
                .param("viewerId", viewerId)
                .query(TweetQueryRepository::toResponse)
                .optional();
    }

    private StatementSpec query(String pageQuery, UUID viewerId, Cursor after, int limit) {
        if (after == null) {
            return jdbc.sql(WITH_COUNTS.formatted(pageQuery.formatted("")))
                    .param("viewerId", viewerId)
                    .param("limit", limit);
        }
        return jdbc.sql(WITH_COUNTS.formatted(pageQuery.formatted(AFTER_CURSOR)))
                .param("viewerId", viewerId)
                .param("createdAt", after.createdAt().atOffset(ZoneOffset.UTC))
                .param("id", after.id())
                .param("limit", limit);
    }

    private static TweetResponse toResponse(ResultSet rs, int rowNum) throws SQLException {
        return new TweetResponse(
                rs.getObject("id", UUID.class),
                rs.getString("content"),
                rs.getObject("created_at", OffsetDateTime.class).toInstant(),
                new TweetResponse.Author(rs.getString("username"), rs.getString("display_name")),
                rs.getLong("like_count"),
                rs.getBoolean("liked_by_me"),
                rs.getLong("comment_count"));
    }
}
