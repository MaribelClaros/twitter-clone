package com.twitterclone.tweet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.twitterclone.TestcontainersConfiguration;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.JdbcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

/**
 * Checks the constraints of the tweets table directly in SQL, without going through the entity, so the database
 * rejects invalid data even if application code has a bug.
 */
@JdbcTest
@Import(TestcontainersConfiguration.class)
class TweetsTableTest {

    private static final String GRINNING_FACE = "😀";

    @Autowired
    private NamedParameterJdbcTemplate jdbc;

    private UUID authorId;

    @BeforeEach
    void createAuthor() {
        authorId = jdbc.queryForObject("""
                INSERT INTO users (email, username, display_name, password_hash)
                VALUES ('ana@example.com', 'ana', 'Ana', 'hash')
                RETURNING id
                """, Map.of(), UUID.class);
    }

    @Test
    void generatesUuidV7IdAndCreationTime() {
        UUID id = insert(authorId, "hello");

        assertThat(id.version()).isEqualTo(7);
        assertThat(jdbc.queryForObject("SELECT created_at FROM tweets WHERE id = :id", Map.of("id", id), Object.class))
                .isNotNull();
    }

    @Test
    void acceptsTwoHundredEightyCharactersCountingCodePoints() {
        insert(authorId, GRINNING_FACE.repeat(280));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 281})
    void rejectsContentOutOfRange(int length) {
        assertRejectedBy("tweets_content_length", () -> insert(authorId, "a".repeat(length)));
    }

    @Test
    void rejectsUnknownAuthor() {
        assertRejectedBy("tweets_author_id_fkey", () -> insert(UUID.randomUUID(), "hello"));
    }

    @Test
    void deletingTheAuthorDeletesTheirTweets() {
        insert(authorId, "hello");

        jdbc.update("DELETE FROM users WHERE id = :id", Map.of("id", authorId));

        assertThat(jdbc.queryForObject("SELECT count(*) FROM tweets", Map.of(), Long.class))
                .isZero();
    }

    private UUID insert(UUID author, String content) {
        return jdbc.queryForObject(
                "INSERT INTO tweets (author_id, content) VALUES (:author, :content) RETURNING id",
                Map.of("author", author, "content", content),
                UUID.class);
    }

    private static void assertRejectedBy(String constraint, Runnable insert) {
        assertThatThrownBy(insert::run)
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining(constraint);
    }
}
