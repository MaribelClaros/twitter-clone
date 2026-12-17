package com.twitterclone.like;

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
@Import({TestcontainersConfiguration.class, LikeRepository.class})
class LikeRepositoryTest {

    @Autowired
    private LikeRepository repository;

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
    void likingTwiceKeepsASingleLike() {
        repository.like(bob, tweet);
        repository.like(bob, tweet);

        assertThat(repository.findStatus(bob, tweet)).contains(new LikeResponse(1, true));
    }

    @Test
    void likingAnUnknownTweetDoesNothing() {
        repository.like(bob, UUID.randomUUID());

        assertThat(jdbc.queryForObject("SELECT count(*) FROM likes", Map.of(), Long.class))
                .isZero();
    }

    @Test
    void unlikeRemovesOnlyThatUsersLike() {
        repository.like(ana, tweet);
        repository.like(bob, tweet);

        repository.unlike(bob, tweet);

        assertThat(repository.findStatus(bob, tweet)).contains(new LikeResponse(1, false));
        assertThat(repository.findStatus(ana, tweet)).contains(new LikeResponse(1, true));
    }

    @Test
    void unlikingWithoutLikingDoesNothing() {
        repository.unlike(bob, tweet);

        assertThat(repository.findStatus(bob, tweet)).contains(new LikeResponse(0, false));
    }

    @Test
    void statusIsEmptyForAnUnknownTweet() {
        assertThat(repository.findStatus(bob, UUID.randomUUID())).isEmpty();
    }

    private UUID insertUser(String username) {
        return jdbc.queryForObject("""
                INSERT INTO users (email, username, display_name, password_hash)
                VALUES (:email, :username, :username, 'hash')
                RETURNING id
                """, Map.of("email", username + "@example.com", "username", username), UUID.class);
    }
}
