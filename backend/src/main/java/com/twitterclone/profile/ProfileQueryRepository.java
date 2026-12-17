package com.twitterclone.profile;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Reads a profile with its counters in a single query. */
@Repository
public class ProfileQueryRepository {

    // Each counter is an index lookup: follows by followee and by follower, and tweets by author
    private static final String PROFILE = """
            SELECT u.username, u.display_name, u.bio, u.created_at,
                   (SELECT count(*) FROM follows f WHERE f.followee_id = u.id) AS followers_count,
                   (SELECT count(*) FROM follows f WHERE f.follower_id = u.id) AS following_count,
                   (SELECT count(*) FROM tweets t WHERE t.author_id = u.id) AS tweets_count,
                   EXISTS (SELECT 1 FROM follows f WHERE f.follower_id = :viewerId AND f.followee_id = u.id)
                       AS followed_by_me
            FROM users u
            WHERE lower(u.username) = lower(:username)
            """;

    private final JdbcClient jdbc;

    public ProfileQueryRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** The profile as seen by the viewer. Case-insensitive on the username. Empty if the user does not exist. */
    public Optional<ProfileResponse> findByUsername(String username, UUID viewerId) {
        return jdbc.sql(PROFILE)
                .param("username", username)
                .param("viewerId", viewerId)
                .query((rs, rowNum) -> new ProfileResponse(
                        rs.getString("username"),
                        rs.getString("display_name"),
                        rs.getString("bio"),
                        rs.getObject("created_at", OffsetDateTime.class).toInstant(),
                        rs.getLong("followers_count"),
                        rs.getLong("following_count"),
                        rs.getLong("tweets_count"),
                        rs.getBoolean("followed_by_me")))
                .optional();
    }
}
