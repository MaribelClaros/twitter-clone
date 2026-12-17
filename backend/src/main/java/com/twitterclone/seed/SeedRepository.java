package com.twitterclone.seed;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Writes the demo content with SQL, because it sets creation times in the past, which the entities leave to the
 * database.
 */
@Repository
class SeedRepository {

    // Any constant works, as long as nothing else in the database takes the same advisory lock
    private static final long SEED_LOCK_KEY = 7_429_131_004L;

    private final JdbcClient jdbc;

    SeedRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Waits until no other instance is seeding. Released when the transaction ends. */
    void lockSeed() {
        jdbc.sql("SELECT pg_advisory_xact_lock(:key)")
                .param("key", SEED_LOCK_KEY)
                .query()
                .singleValue();
    }

    boolean hasUsers() {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM users)")
                .query(Boolean.class)
                .single();
    }

    UUID insertUser(DemoData.User user, String passwordHash) {
        return jdbc.sql("""
                        INSERT INTO users (email, username, display_name, bio, password_hash, created_at)
                        VALUES (:email, :username, :displayName, :bio, :passwordHash, :createdAt)
                        RETURNING id
                        """)
                .param("email", user.email())
                .param("username", user.username())
                .param("displayName", user.displayName())
                .param("bio", user.bio())
                .param("passwordHash", passwordHash)
                .param("createdAt", user.createdAt().atOffset(ZoneOffset.UTC))
                .query(UUID.class)
                .single();
    }

    UUID insertTweet(UUID authorId, String content, Instant createdAt) {
        return jdbc.sql("""
                        INSERT INTO tweets (author_id, content, created_at)
                        VALUES (:authorId, :content, :createdAt)
                        RETURNING id
                        """)
                .param("authorId", authorId)
                .param("content", content)
                .param("createdAt", createdAt.atOffset(ZoneOffset.UTC))
                .query(UUID.class)
                .single();
    }

    void insertFollow(UUID followerId, UUID followeeId, Instant createdAt) {
        jdbc.sql("""
                        INSERT INTO follows (follower_id, followee_id, created_at)
                        VALUES (:followerId, :followeeId, :createdAt)
                        """)
                .param("followerId", followerId)
                .param("followeeId", followeeId)
                .param("createdAt", createdAt.atOffset(ZoneOffset.UTC))
                .update();
    }

    void insertLike(UUID userId, UUID tweetId) {
        jdbc.sql("INSERT INTO likes (user_id, tweet_id) VALUES (:userId, :tweetId)")
                .param("userId", userId)
                .param("tweetId", tweetId)
                .update();
    }
}
