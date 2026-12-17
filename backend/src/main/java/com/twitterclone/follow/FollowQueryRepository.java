package com.twitterclone.follow;

import com.twitterclone.common.pagination.Cursor;
import com.twitterclone.user.UserSummary;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * The followers and following lists, projected straight to DTOs in a single query. Each list is ordered newest follow
 * first by follow time and user id, and continues after a cursor when there is one. The queries are composed with %s,
 * always filled with constants of this class and never with request input, which is bound as parameters.
 */
@Repository
class FollowQueryRepository {

    // Row comparisons match the order of follows_followee_created_at_idx and follows_follower_created_at_idx, so
    // PostgreSQL seeks straight to the cursor
    private static final String FOLLOWERS_AFTER_CURSOR = "AND (f.created_at, f.follower_id) < (:createdAt, :id)";
    private static final String FOLLOWING_AFTER_CURSOR = "AND (f.created_at, f.followee_id) < (:createdAt, :id)";

    private static final String FOLLOWERS = """
            SELECT f.follower_id AS user_id, f.created_at, u.username, u.display_name, u.bio
            FROM follows f
            JOIN users u ON u.id = f.follower_id
            WHERE f.followee_id = :userId
              %s
            ORDER BY f.created_at DESC, f.follower_id DESC
            LIMIT :limit
            """;

    private static final String FOLLOWING = """
            SELECT f.followee_id AS user_id, f.created_at, u.username, u.display_name, u.bio
            FROM follows f
            JOIN users u ON u.id = f.followee_id
            WHERE f.follower_id = :userId
              %s
            ORDER BY f.created_at DESC, f.followee_id DESC
            LIMIT :limit
            """;

    // Checking outside the page query guarantees it runs once per returned user. The viewer cannot follow themself, so
    // they always show as not followed.
    private static final String WITH_FOLLOWED_BY_ME = """
            SELECT page.user_id, page.created_at, page.username, page.display_name, page.bio,
                   EXISTS (SELECT 1 FROM follows mine
                           WHERE mine.follower_id = :viewerId AND mine.followee_id = page.user_id) AS followed_by_me
            FROM (%s) page
            ORDER BY page.created_at DESC, page.user_id DESC
            """;

    private final JdbcClient jdbc;

    FollowQueryRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Up to {@code limit} users who follow the user, with whether the viewer follows each of them. */
    List<FollowRow> findFollowers(UUID userId, UUID viewerId, Cursor after, int limit) {
        return query(
                after == null ? FOLLOWERS.formatted("") : FOLLOWERS.formatted(FOLLOWERS_AFTER_CURSOR),
                userId,
                viewerId,
                after,
                limit);
    }

    /** Up to {@code limit} users the user follows, with whether the viewer follows each of them. */
    List<FollowRow> findFollowing(UUID userId, UUID viewerId, Cursor after, int limit) {
        return query(
                after == null ? FOLLOWING.formatted("") : FOLLOWING.formatted(FOLLOWING_AFTER_CURSOR),
                userId,
                viewerId,
                after,
                limit);
    }

    private List<FollowRow> query(String pageQuery, UUID userId, UUID viewerId, Cursor after, int limit) {
        JdbcClient.StatementSpec statement = jdbc.sql(WITH_FOLLOWED_BY_ME.formatted(pageQuery))
                .param("userId", userId)
                .param("viewerId", viewerId)
                .param("limit", limit);
        if (after != null) {
            statement = statement
                    .param("createdAt", after.createdAt().atOffset(ZoneOffset.UTC))
                    .param("id", after.id());
        }
        return statement.query(FollowQueryRepository::toRow).list();
    }

    private static FollowRow toRow(ResultSet rs, int rowNum) throws SQLException {
        return new FollowRow(
                rs.getObject("user_id", UUID.class),
                rs.getObject("created_at", OffsetDateTime.class).toInstant(),
                new UserSummary(
                        rs.getString("username"),
                        rs.getString("display_name"),
                        rs.getString("bio"),
                        rs.getBoolean("followed_by_me")));
    }

    /**
     * A row of a follow list. The user id and the follow time only build the cursor and never reach the response.
     */
    record FollowRow(UUID userId, Instant followedAt, UserSummary user) {

        Cursor cursor() {
            return new Cursor(followedAt, userId);
        }
    }
}
