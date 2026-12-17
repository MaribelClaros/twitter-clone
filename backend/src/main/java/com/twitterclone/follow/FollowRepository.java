package com.twitterclone.follow;

import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Follows are plain pairs of users with no behavior of their own, so they are written with SQL instead of mapping an
 * entity.
 */
@Repository
public class FollowRepository {

    private final JdbcClient jdbc;

    public FollowRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Does nothing if the follow already exists, even when two identical requests run at the same time. */
    public void follow(UUID followerId, UUID followeeId) {
        jdbc.sql("""
                        INSERT INTO follows (follower_id, followee_id)
                        VALUES (:followerId, :followeeId)
                        ON CONFLICT (follower_id, followee_id) DO NOTHING
                        """)
                .param("followerId", followerId)
                .param("followeeId", followeeId)
                .update();
    }

    /** Does nothing if the follow does not exist. */
    public void unfollow(UUID followerId, UUID followeeId) {
        jdbc.sql("DELETE FROM follows WHERE follower_id = :followerId AND followee_id = :followeeId")
                .param("followerId", followerId)
                .param("followeeId", followeeId)
                .update();
    }
}
