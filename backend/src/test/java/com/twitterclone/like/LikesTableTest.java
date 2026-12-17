package com.twitterclone.like;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.twitterclone.TestcontainersConfiguration;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.JdbcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

/**
 * Checks the constraints of the likes table directly in SQL, so the database rejects invalid data even if application
 * code has a bug.
 */
@JdbcTest
@Import(TestcontainersConfiguration.class)
class LikesTableTest {

    @Autowired
    private NamedParameterJdbcTemplate jdbc;

    private UUID ana;
    private UUID bob;
    private UUID tweet;

    @BeforeEach
    void createUsersAndTweet() {
        ana = insertUser("ana");
        bob = insertUser("bob");
        tweet = jdbc.queryForObject(
                "INSERT INTO tweets (author_id, content) VALUES (:author, 'hello') RETURNING id",
                Map.of("author", ana),
                UUID.class);
    }

    @Test
    void setsCreationTime() {
        insert(bob, tweet);

        assertThat(jdbc.queryForObject("SELECT created_at FROM likes", Map.of(), Object.class))
                .isNotNull();
    }

    @Test
    void allowsLikingYourOwnTweet() {
        insert(ana, tweet);

        assertThat(count()).isOne();
    }

    @Test
    void rejectsDuplicateLike() {
        insert(bob, tweet);

        assertRejectedBy("likes_pkey", () -> insert(bob, tweet));
    }

    @Test
    void rejectsUnknownUser() {
        assertRejectedBy("likes_user_id_fkey", () -> insert(UUID.randomUUID(), tweet));
    }

    @Test
    void rejectsUnknownTweet() {
        assertRejectedBy("likes_tweet_id_fkey", () -> insert(bob, UUID.randomUUID()));
    }

    @Test
    void deletingTheTweetDeletesItsLikes() {
        insert(bob, tweet);

        jdbc.update("DELETE FROM tweets WHERE id = :id", Map.of("id", tweet));

        assertThat(count()).isZero();
    }

    @Test
    void deletingTheUserDeletesTheirLikes() {
        insert(bob, tweet);

        jdbc.update("DELETE FROM users WHERE id = :id", Map.of("id", bob));

        assertThat(count()).isZero();
    }

    private UUID insertUser(String username) {
        return jdbc.queryForObject("""
                INSERT INTO users (email, username, display_name, password_hash)
                VALUES (:email, :username, :username, 'hash')
                RETURNING id
                """, Map.of("email", username + "@example.com", "username", username), UUID.class);
    }

    private void insert(UUID user, UUID tweetId) {
        jdbc.update(
                "INSERT INTO likes (user_id, tweet_id) VALUES (:user, :tweet)", Map.of("user", user, "tweet", tweetId));
    }

    private long count() {
        return jdbc.queryForObject("SELECT count(*) FROM likes", Map.of(), Long.class);
    }

    private static void assertRejectedBy(String constraint, Runnable insert) {
        assertThatThrownBy(insert::run)
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining(constraint);
    }
}
