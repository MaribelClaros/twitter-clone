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

        List<TweetResponse> tweets = repository.findByAuthor(ana, null, 10);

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

        assertThat(repository.findByAuthor(ana, null, 10))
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

        List<TweetResponse> page = repository.findByAuthor(ana, new Cursor(NOON, higher), 10);

        assertThat(page).extracting(TweetResponse::content).containsExactly("tie, lower id", "oldest");
    }

    @Test
    void returnsAtMostTheLimit() {
        for (int i = 0; i < 3; i++) {
            insertTweet(ana, "tweet " + i, NOON.plusSeconds(i));
        }

        assertThat(repository.findByAuthor(ana, null, 2))
                .extracting(TweetResponse::content)
                .containsExactly("tweet 2", "tweet 1");
    }

    private UUID insertUser(String username) {
        return jdbc.queryForObject("""
                INSERT INTO users (email, username, display_name, password_hash)
                VALUES (:email, :username, initcap(:username), 'hash')
                RETURNING id
                """, Map.of("email", username + "@example.com", "username", username), UUID.class);
    }

    private void insertTweet(UUID author, String content, Instant createdAt) {
        insertTweet(author, UUID.randomUUID(), content, createdAt);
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
