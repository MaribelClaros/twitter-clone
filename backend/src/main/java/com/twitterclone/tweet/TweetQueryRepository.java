package com.twitterclone.tweet;

import com.twitterclone.common.pagination.Cursor;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** List reads projected straight to DTOs in a single query, without loading entities. */
@Repository
public class TweetQueryRepository {

    private static final String SELECT_TWEETS = """
            SELECT t.id, t.content, t.created_at, u.username, u.display_name
            FROM tweets t
            JOIN users u ON u.id = t.author_id
            WHERE t.author_id = :authorId
            """;

    // Row comparison matches the index order (author_id, created_at DESC, id DESC), so PostgreSQL seeks straight to the
    // cursor instead of skipping rows like OFFSET would
    private static final String AFTER_CURSOR = """
              AND (t.created_at, t.id) < (:createdAt, :id)
            """;

    private static final String NEWEST_FIRST = """
            ORDER BY t.created_at DESC, t.id DESC
            LIMIT :limit
            """;

    private final JdbcClient jdbc;

    public TweetQueryRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Up to {@code limit} tweets of the author, newest first, starting after the cursor when there is one. */
    public List<TweetResponse> findByAuthor(UUID authorId, Cursor after, int limit) {
        if (after == null) {
            return jdbc.sql(SELECT_TWEETS + NEWEST_FIRST)
                    .param("authorId", authorId)
                    .param("limit", limit)
                    .query(TweetQueryRepository::toResponse)
                    .list();
        }
        return jdbc.sql(SELECT_TWEETS + AFTER_CURSOR + NEWEST_FIRST)
                .param("authorId", authorId)
                .param("createdAt", after.createdAt().atOffset(ZoneOffset.UTC))
                .param("id", after.id())
                .param("limit", limit)
                .query(TweetQueryRepository::toResponse)
                .list();
    }

    private static TweetResponse toResponse(ResultSet rs, int rowNum) throws SQLException {
        return new TweetResponse(
                rs.getObject("id", UUID.class),
                rs.getString("content"),
                rs.getObject("created_at", OffsetDateTime.class).toInstant(),
                new TweetResponse.Author(rs.getString("username"), rs.getString("display_name")));
    }
}
