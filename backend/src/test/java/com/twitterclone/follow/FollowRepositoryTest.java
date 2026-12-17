package com.twitterclone.follow;

import static org.assertj.core.api.Assertions.assertThat;

import com.twitterclone.TestcontainersConfiguration;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.JdbcTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

@JdbcTest
@Import({TestcontainersConfiguration.class, FollowRepository.class})
class FollowRepositoryTest {

    @Autowired
    private FollowRepository repository;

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
    void followingTwiceKeepsASingleFollow() {
        repository.follow(ana, bob);
        repository.follow(ana, bob);

        assertThat(follows(ana, bob)).isOne();
    }

    @Test
    void unfollowRemovesOnlyThatDirection() {
        repository.follow(ana, bob);
        repository.follow(bob, ana);

        repository.unfollow(ana, bob);

        assertThat(follows(ana, bob)).isZero();
        assertThat(follows(bob, ana)).isOne();
    }

    @Test
    void unfollowingWithoutFollowingDoesNothing() {
        repository.unfollow(ana, bob);

        assertThat(follows(ana, bob)).isZero();
    }

    private UUID insertUser(String username) {
        return jdbc.queryForObject("""
                INSERT INTO users (email, username, display_name, password_hash)
                VALUES (:email, :username, :username, 'hash')
                RETURNING id
                """, Map.of("email", username + "@example.com", "username", username), UUID.class);
    }

    private long follows(UUID follower, UUID followee) {
        return jdbc.queryForObject(
                "SELECT count(*) FROM follows WHERE follower_id = :follower AND followee_id = :followee",
                Map.of("follower", follower, "followee", followee),
                Long.class);
    }
}
