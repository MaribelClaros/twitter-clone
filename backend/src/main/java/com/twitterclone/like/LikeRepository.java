package com.twitterclone.like;

import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Likes are plain pairs of a user and a tweet, so they are written with SQL instead of mapping an entity. */
@Repository
public class LikeRepository {

    private final JdbcClient jdbc;

    public LikeRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Does nothing if the like already exists, even when two identical requests run at the same time, or if the tweet
     * does not exist.
     */
    public void like(UUID userId, UUID tweetId) {
        jdbc.sql("""
                        INSERT INTO likes (user_id, tweet_id)
                        SELECT :userId, t.id FROM tweets t WHERE t.id = :tweetId
                        ON CONFLICT (user_id, tweet_id) DO NOTHING
                        """).param("userId", userId).param("tweetId", tweetId).update();
    }

    /** Does nothing if the like does not exist. */
    public void unlike(UUID userId, UUID tweetId) {
        jdbc.sql("DELETE FROM likes WHERE user_id = :userId AND tweet_id = :tweetId")
                .param("userId", userId)
                .param("tweetId", tweetId)
                .update();
    }

    /** The tweet's like count and whether the user liked it. Empty if the tweet does not exist. */
    public Optional<LikeResponse> findStatus(UUID userId, UUID tweetId) {
        return jdbc.sql("""
                        SELECT (SELECT count(*) FROM likes l WHERE l.tweet_id = t.id) AS like_count,
                               EXISTS (SELECT 1 FROM likes l WHERE l.tweet_id = t.id AND l.user_id = :userId)
                                   AS liked_by_me
                        FROM tweets t
                        WHERE t.id = :tweetId
                        """)
                .param("userId", userId)
                .param("tweetId", tweetId)
                .query((rs, rowNum) -> new LikeResponse(rs.getLong("like_count"), rs.getBoolean("liked_by_me")))
                .optional();
    }
}
