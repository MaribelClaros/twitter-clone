package com.twitterclone.tweet;

import static org.assertj.core.api.Assertions.assertThat;

import com.twitterclone.TestcontainersConfiguration;
import com.twitterclone.common.pagination.Cursor;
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
@Import({TestcontainersConfiguration.class, TweetQueryRepository.class})
class TweetQueryRepositoryTest {

    private static final Instant NOON = Instant.parse("2026-12-16T12:00:00.000001Z");

    @Autowired
    private TweetQueryRepository repository;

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
    void returnsOnlyTheAuthorsTweetsNewestFirstWithTheirAuthor() {
        insertTweet(ana, "first", NOON);
        insertTweet(bob, "not ana's", NOON.plusSeconds(1));
        insertTweet(ana, "second", NOON.plusSeconds(2));

        List<TweetResponse> tweets = repository.findByAuthor(ana, ana, null, 10);

        assertThat(tweets).extracting(TweetResponse::content).containsExactly("second", "first");
        assertThat(tweets.getFirst().author()).isEqualTo(new TweetResponse.Author("ana", "Ana"));
        assertThat(tweets.getFirst().createdAt()).isEqualTo(NOON.plusSeconds(2));
    }

    @Test
    void breaksTiesOnCreationTimeByIdDescending() {
        UUID lower = UUID.fromString("01a28100-0000-7000-8000-000000000001");
        UUID higher = UUID.fromString("01a28100-0000-7000-8000-000000000002");
        insertTweet(ana, lower, "lower id", NOON);
        insertTweet(ana, higher, "higher id", NOON);

        assertThat(repository.findByAuthor(ana, ana, null, 10))
                .extracting(TweetResponse::content)
                .containsExactly("higher id", "lower id");
    }

    @Test
    void continuesRightAfterTheCursorEvenBetweenTweetsCreatedAtTheSameTime() {
        UUID lower = UUID.fromString("01a28100-0000-7000-8000-000000000001");
        UUID higher = UUID.fromString("01a28100-0000-7000-8000-000000000002");
        insertTweet(ana, "newest", NOON.plusSeconds(1));
        insertTweet(ana, higher, "tie, higher id", NOON);
        insertTweet(ana, lower, "tie, lower id", NOON);
        insertTweet(ana, "oldest", NOON.minusSeconds(1));

        List<TweetResponse> page = repository.findByAuthor(ana, ana, new Cursor(NOON, higher), 10);

        assertThat(page).extracting(TweetResponse::content).containsExactly("tie, lower id", "oldest");
    }

    @Test
    void returnsAtMostTheLimit() {
        for (int i = 0; i < 3; i++) {
            insertTweet(ana, "tweet " + i, NOON.plusSeconds(i));
        }

        assertThat(repository.findByAuthor(ana, ana, null, 2))
                .extracting(TweetResponse::content)
                .containsExactly("tweet 2", "tweet 1");
    }

    @Test
    void timelineHasOwnAndFollowedTweetsOnlyNewestFirst() {
        UUID carl = insertUser("carl");
        follow(ana, bob);
        insertTweet(ana, "ana 1", NOON);
        insertTweet(bob, "bob 1", NOON.plusSeconds(1));
        insertTweet(carl, "carl, not followed", NOON.plusSeconds(2));
        insertTweet(ana, "ana 2", NOON.plusSeconds(3));

        assertThat(repository.findTimeline(ana, null, 10))
                .extracting(TweetResponse::content)
                .containsExactly("ana 2", "bob 1", "ana 1");
    }

    @Test
    void timelineOfSomeoneWhoFollowsNobodyHasTheirOwnTweets() {
        insertTweet(ana, "ana", NOON);
        insertTweet(bob, "bob", NOON.plusSeconds(1));

        assertThat(repository.findTimeline(ana, null, 10))
                .extracting(TweetResponse::content)
                .containsExactly("ana");
    }

    @Test
    void timelineFollowingIsOneWay() {
        follow(bob, ana);
        insertTweet(bob, "bob", NOON);

        assertThat(repository.findTimeline(ana, null, 10)).isEmpty();
    }

    // Each author contributes at most a page of their newest tweets, so the merge must still pick the overall newest
    @Test
    void timelineMergesAuthorsByTimeWhenOneAuthorHasManyNewerTweets() {
        follow(ana, bob);
        insertTweet(ana, "ana old", NOON);
        for (int i = 1; i <= 3; i++) {
            insertTweet(bob, "bob " + i, NOON.plusSeconds(i));
        }
        insertTweet(ana, "ana new", NOON.plusSeconds(10));

        assertThat(repository.findTimeline(ana, null, 3))
                .extracting(TweetResponse::content)
                .containsExactly("ana new", "bob 3", "bob 2");
    }

    @Test
    void timelineContinuesAfterTheCursorAcrossAuthorsAndTies() {
        follow(ana, bob);
        UUID lower = UUID.fromString("01a28100-0000-7000-8000-000000000001");
        UUID higher = UUID.fromString("01a28100-0000-7000-8000-000000000002");
        insertTweet(bob, "newest", NOON.plusSeconds(1));
        insertTweet(ana, higher, "tie, higher id", NOON);
        insertTweet(bob, lower, "tie, lower id", NOON);
        insertTweet(ana, "oldest", NOON.minusSeconds(1));

        assertThat(repository.findTimeline(ana, new Cursor(NOON, higher), 10))
                .extracting(TweetResponse::content)
                .containsExactly("tie, lower id", "oldest");
    }

    @Test
    void profileHasTheLikeCountAndWhetherTheViewerLikedEachTweet() {
        UUID liked = insertTweet(ana, "liked by bob and ana", NOON.plusSeconds(1));
        UUID notLiked = insertTweet(ana, "liked by nobody", NOON);
        like(bob, liked);
        like(ana, liked);

        List<TweetResponse> seenByBob = repository.findByAuthor(ana, bob, null, 10);

        assertThat(seenByBob).extracting(TweetResponse::id).containsExactly(liked, notLiked);
        assertThat(seenByBob).extracting(TweetResponse::likeCount).containsExactly(2L, 0L);
        assertThat(seenByBob).extracting(TweetResponse::likedByMe).containsExactly(true, false);
    }

    @Test
    void timelineHasTheLikeStateForTheUser() {
        follow(ana, bob);
        UUID tweet = insertTweet(bob, "bob", NOON);
        like(bob, tweet);

        TweetResponse seenByAna = repository.findTimeline(ana, null, 10).getFirst();

        assertThat(seenByAna.likeCount()).isOne();
        assertThat(seenByAna.likedByMe()).isFalse();
    }

    private void like(UUID user, UUID tweet) {
        jdbc.update(
                "INSERT INTO likes (user_id, tweet_id) VALUES (:user, :tweet)", Map.of("user", user, "tweet", tweet));
    }

    private void follow(UUID follower, UUID followee) {
        jdbc.update(
                "INSERT INTO follows (follower_id, followee_id) VALUES (:follower, :followee)",
                Map.of("follower", follower, "followee", followee));
    }

    private UUID insertUser(String username) {
        return jdbc.queryForObject("""
                INSERT INTO users (email, username, display_name, password_hash)
                VALUES (:email, :username, initcap(:username), 'hash')
                RETURNING id
                """, Map.of("email", username + "@example.com", "username", username), UUID.class);
    }

    private UUID insertTweet(UUID author, String content, Instant createdAt) {
        UUID id = UUID.randomUUID();
        insertTweet(author, id, content, createdAt);
        return id;
    }

    private void insertTweet(UUID author, UUID id, String content, Instant createdAt) {
        jdbc.update(
                """
                INSERT INTO tweets (id, author_id, content, created_at)
                VALUES (:id, :author, :content, :createdAt)
                """,
                Map.of(
                        "id", id,
                        "author", author,
                        "content", content,
                        "createdAt", createdAt.atOffset(ZoneOffset.UTC)));
    }
}
