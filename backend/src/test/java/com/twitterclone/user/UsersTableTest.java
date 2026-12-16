package com.twitterclone.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.twitterclone.TestcontainersConfiguration;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.JdbcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

/**
 * Checks the constraints of the users table directly in SQL, without going through the entity,
 * so the database rejects invalid data even if application code has a bug.
 */
@JdbcTest
@Import(TestcontainersConfiguration.class)
class UsersTableTest {

    private static final String GRINNING_FACE = "😀";

    @Autowired
    private NamedParameterJdbcTemplate jdbc;

    @Test
    void generatesUuidV7IdAndDefaultsWhenOmitted() {
        insert("ana@example.com", "ana", "Ana");

        Map<String, Object> row = jdbc.queryForMap(
                "SELECT id, bio, created_at FROM users WHERE username = 'ana'", Map.of());
        assertThat(((UUID) row.get("id")).version()).isEqualTo(7);
        assertThat(row.get("bio")).isEqualTo("");
        assertThat(row.get("created_at")).isNotNull();
    }

    @Test
    void rejectsEmailWithUppercase() {
        assertRejectedBy("users_email_lowercase", () -> insert("Ana@example.com", "ana", "Ana"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "ABC_def_123", "abcdefghijklmno"})
    void acceptsValidUsername(String username) {
        insert("ana@example.com", username, "Ana");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "ab", "abcdefghijklmnop", "ana-b", "ana b", "ana.b", "añoño"})
    void rejectsInvalidUsername(String username) {
        assertRejectedBy("users_username_format", () -> insert("ana@example.com", username, "Ana"));
    }

    @Test
    void acceptsDisplayNameOfFiftyCharactersCountingCodePoints() {
        insert("ana@example.com", "ana", GRINNING_FACE.repeat(50));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 51})
    void rejectsDisplayNameOutOfRange(int length) {
        assertRejectedBy("users_display_name_length", () -> insert("ana@example.com", "ana", "a".repeat(length)));
    }

    @Test
    void acceptsBioOfOneHundredSixtyCharactersCountingCodePoints() {
        insertWithBio(GRINNING_FACE.repeat(160));
    }

    @Test
    void rejectsBioLongerThanOneHundredSixtyCharacters() {
        assertRejectedBy("users_bio_length", () -> insertWithBio("a".repeat(161)));
    }

    private void insert(String email, String username, String displayName) {
        jdbc.update("""
                INSERT INTO users (email, username, display_name, password_hash)
                VALUES (:email, :username, :displayName, 'hash')
                """,
                Map.of("email", email, "username", username, "displayName", displayName));
    }

    private void insertWithBio(String bio) {
        jdbc.update("""
                INSERT INTO users (email, username, display_name, password_hash, bio)
                VALUES ('ana@example.com', 'ana', 'Ana', 'hash', :bio)
                """,
                Map.of("bio", bio));
    }

    private static void assertRejectedBy(String constraint, Runnable insert) {
        assertThatThrownBy(insert::run)
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining(constraint);
    }
}
