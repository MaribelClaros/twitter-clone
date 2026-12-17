package com.twitterclone.follow;

import static org.assertj.core.api.Assertions.assertThat;

import com.twitterclone.TestcontainersConfiguration;
import com.twitterclone.follow.FollowQueryRepository.FollowRow;
import com.twitterclone.user.UserSummary;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.JdbcTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

@JdbcTest
@Import({TestcontainersConfiguration.class, FollowQueryRepository.class})
class FollowQueryRepositoryTest {

    private static final Instant NOON = Instant.parse("2026-12-16T12:00:00Z");

    @Autowired
    private FollowQueryRepository repository;

    @Autowired
    private NamedParameterJdbcTemplate jdbc;

    private UUID ana;
    private UUID bob;
    private UUID carl;
    private UUID dana;

    @BeforeEach
    void createUsers() {
        ana = insertUser("ana");
        bob = insertUser("bob");
        carl = insertUser("carl");
        dana = insertUser("dana");
    }

    @Test
    void followersAreNewestFollowFirst() {
        follow(bob, ana, NOON.minusSeconds(2));
        follow(dana, ana, NOON);
        follow(carl, ana, NOON.minusSeconds(1));
        follow(ana, bob, NOON.plusSeconds(1));

        assertThat(usernames(repository.findFollowers(ana, ana, null, 10))).containsExactly("dana", "carl", "bob");
    }

    @Test
    void followingIsNewestFollowFirst() {
        follow(ana, bob, NOON.minusSeconds(1));
        follow(ana, carl, NOON);
        follow(dana, ana, NOON.plusSeconds(1));

        assertThat(usernames(repository.findFollowing(ana, ana, null, 10))).containsExactly("carl", "bob");
    }

    @Test
    void hasTheProfileFieldsOfEachUser() {
        jdbc.update("UPDATE users SET display_name = 'Bob B', bio = 'hi' WHERE id = :id", Map.of("id", bob));
        follow(bob, ana, NOON);

        assertThat(repository.findFollowers(ana, ana, null, 10)).singleElement().satisfies(row -> {
            assertThat(row.userId()).isEqualTo(bob);
            assertThat(row.followedAt()).isEqualTo(NOON);
            assertThat(row.user()).isEqualTo(new UserSummary("bob", "Bob B", "hi", false));
        });
    }

    @Test
    void tellsWhetherTheViewerFollowsEachUser() {
        follow(bob, ana, NOON);
        follow(carl, ana, NOON.minusSeconds(1));
        follow(dana, bob, NOON);

        List<FollowRow> rows = repository.findFollowers(ana, dana, null, 10);

        assertThat(rows).extracting(row -> row.user().followedByMe()).containsExactly(true, false);
    }

    @Test
    void theViewerShowsAsNotFollowedInTheirOwnEntry() {
        follow(bob, ana, NOON);

        assertThat(repository.findFollowers(ana, bob, null, 10))
                .singleElement()
                .extracting(row -> row.user().followedByMe())
                .isEqualTo(false);
    }

    @Test
    void returnsAtMostTheLimit() {
        follow(bob, ana, NOON);
        follow(carl, ana, NOON.minusSeconds(1));
        follow(dana, ana, NOON.minusSeconds(2));

        assertThat(usernames(repository.findFollowers(ana, ana, null, 2))).containsExactly("bob", "carl");
    }

    @Test
    void followersContinueRightAfterTheCursorEvenBetweenFollowsAtTheSameTime() {
        UUID higher = higherId(bob, carl);
        UUID lower = higher.equals(bob) ? carl : bob;
        follow(higher, ana, NOON);
        follow(lower, ana, NOON);
        follow(dana, ana, NOON.minusSeconds(1));

        FollowRow first = repository.findFollowers(ana, ana, null, 1).getFirst();
        assertThat(first.userId()).isEqualTo(higher);

        List<FollowRow> page = repository.findFollowers(ana, ana, first.cursor(), 10);

        assertThat(page).extracting(FollowRow::userId).containsExactly(lower, dana);
    }

    @Test
    void followingContinuesRightAfterTheCursorEvenBetweenFollowsAtTheSameTime() {
        UUID higher = higherId(bob, carl);
        UUID lower = higher.equals(bob) ? carl : bob;
        follow(ana, higher, NOON);
        follow(ana, lower, NOON);
        follow(ana, dana, NOON.minusSeconds(1));

        FollowRow first = repository.findFollowing(ana, ana, null, 1).getFirst();
        assertThat(first.userId()).isEqualTo(higher);

        List<FollowRow> page = repository.findFollowing(ana, ana, first.cursor(), 10);

        assertThat(page).extracting(FollowRow::userId).containsExactly(lower, dana);
    }

    @Test
    void isEmptyForAUserWithoutFollows() {
        assertThat(repository.findFollowers(ana, ana, null, 10)).isEmpty();
        assertThat(repository.findFollowing(ana, ana, null, 10)).isEmpty();
    }

    private static List<String> usernames(List<FollowRow> rows) {
        return rows.stream().map(row -> row.user().username()).toList();
    }

    // Asks PostgreSQL because Java compares UUIDs as signed numbers, which is not the order of the index
    private UUID higherId(UUID first, UUID second) {
        return jdbc.queryForObject(
                "SELECT greatest(:first, :second)", Map.of("first", first, "second", second), UUID.class);
    }

    private UUID insertUser(String username) {
        return jdbc.queryForObject("""
                INSERT INTO users (email, username, display_name, password_hash)
                VALUES (:email, :username, :username, 'hash')
                RETURNING id
                """, Map.of("email", username + "@example.com", "username", username), UUID.class);
    }

    private void follow(UUID follower, UUID followee, Instant at) {
        jdbc.update(
                "INSERT INTO follows (follower_id, followee_id, created_at) VALUES (:follower, :followee, :at)",
                Map.of("follower", follower, "followee", followee, "at", at.atOffset(ZoneOffset.UTC)));
    }
}
