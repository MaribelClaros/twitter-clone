package com.twitterclone.profile;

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
@Import({TestcontainersConfiguration.class, ProfileQueryRepository.class})
class ProfileQueryRepositoryTest {

    @Autowired
    private ProfileQueryRepository repository;

    @Autowired
    private NamedParameterJdbcTemplate jdbc;

    private UUID ana;
    private UUID bob;
    private UUID carl;

    @BeforeEach
    void createUsers() {
        ana = insertUser("ana");
        bob = insertUser("bob");
        carl = insertUser("carl");
    }

    @Test
    void countsFollowersFollowingAndTweets() {
        follow(bob, ana);
        follow(carl, ana);
        follow(ana, bob);
        tweet(ana);
        tweet(ana);
        tweet(bob);

        ProfileResponse profile = repository.findByUsername("ana", carl).orElseThrow();

        assertThat(profile.username()).isEqualTo("ana");
        assertThat(profile.displayName()).isEqualTo("ana");
        assertThat(profile.bio()).isEmpty();
        assertThat(profile.createdAt()).isNotNull();
        assertThat(profile.followersCount()).isEqualTo(2);
        assertThat(profile.followingCount()).isEqualTo(1);
        assertThat(profile.tweetsCount()).isEqualTo(2);
    }

    @Test
    void tellsWhetherTheViewerFollowsTheUser() {
        follow(bob, ana);

        assertThat(repository.findByUsername("ana", bob).orElseThrow().followedByMe())
                .isTrue();
        assertThat(repository.findByUsername("ana", carl).orElseThrow().followedByMe())
                .isFalse();
    }

    @Test
    void ownProfileIsNeverFollowedByMe() {
        assertThat(repository.findByUsername("ana", ana).orElseThrow().followedByMe())
                .isFalse();
    }

    @Test
    void findsTheUserIgnoringCase() {
        assertThat(repository.findByUsername("ANA", bob))
                .get()
                .extracting(ProfileResponse::username)
                .isEqualTo("ana");
    }

    @Test
    void isEmptyForAnUnknownUser() {
        assertThat(repository.findByUsername("ghost", ana)).isEmpty();
    }

    private UUID insertUser(String username) {
        return jdbc.queryForObject("""
                INSERT INTO users (email, username, display_name, password_hash)
                VALUES (:email, :username, :username, 'hash')
                RETURNING id
                """, Map.of("email", username + "@example.com", "username", username), UUID.class);
    }

    private void follow(UUID follower, UUID followee) {
        jdbc.update(
                "INSERT INTO follows (follower_id, followee_id) VALUES (:follower, :followee)",
                Map.of("follower", follower, "followee", followee));
    }

    private void tweet(UUID author) {
        jdbc.update("INSERT INTO tweets (author_id, content) VALUES (:author, 'hello')", Map.of("author", author));
    }
}
