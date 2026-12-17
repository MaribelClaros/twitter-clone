package com.twitterclone.follow;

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
 * Checks the constraints of the follows table directly in SQL, so the database rejects invalid data even if
 * application code has a bug.
 */
@JdbcTest
@Import(TestcontainersConfiguration.class)
class FollowsTableTest {

    @Autowired
    private NamedParameterJdbcTemplate jdbc;

    private UUID ana;
    private UUID bob;

    @BeforeEach
    void createUsers() {
        ana = insertUser("ana");
        bob = insertUser("bob");
    }

    @Test
    void setsCreationTime() {
        insert(ana, bob);

        assertThat(jdbc.queryForObject("SELECT created_at FROM follows", Map.of(), Object.class))
                .isNotNull();
    }

    @Test
    void allowsFollowingEachOther() {
        insert(ana, bob);
        insert(bob, ana);

        assertThat(count()).isEqualTo(2);
    }

    @Test
    void rejectsDuplicateFollow() {
        insert(ana, bob);

        assertRejectedBy("follows_pkey", () -> insert(ana, bob));
    }

    @Test
    void rejectsFollowingYourself() {
        assertRejectedBy("follows_not_self", () -> insert(ana, ana));
    }

    @Test
    void rejectsUnknownFollower() {
        assertRejectedBy("follows_follower_id_fkey", () -> insert(UUID.randomUUID(), bob));
    }

    @Test
    void rejectsUnknownFollowee() {
        assertRejectedBy("follows_followee_id_fkey", () -> insert(ana, UUID.randomUUID()));
    }

    @Test
    void deletingAUserDeletesTheirFollowsBothWays() {
        UUID carl = insertUser("carl");
        insert(ana, bob);
        insert(bob, ana);
        insert(carl, bob);

        jdbc.update("DELETE FROM users WHERE id = :id", Map.of("id", ana));

        assertThat(count()).isOne();
    }

    private UUID insertUser(String username) {
        return jdbc.queryForObject("""
                INSERT INTO users (email, username, display_name, password_hash)
                VALUES (:email, :username, :username, 'hash')
                RETURNING id
                """, Map.of("email", username + "@example.com", "username", username), UUID.class);
    }

    private void insert(UUID follower, UUID followee) {
        jdbc.update(
                "INSERT INTO follows (follower_id, followee_id) VALUES (:follower, :followee)",
                Map.of("follower", follower, "followee", followee));
    }

    private long count() {
        return jdbc.queryForObject("SELECT count(*) FROM follows", Map.of(), Long.class);
    }

    private static void assertRejectedBy(String constraint, Runnable insert) {
        assertThatThrownBy(insert::run)
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining(constraint);
    }
}
