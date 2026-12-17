package com.twitterclone.search;

import static org.assertj.core.api.Assertions.assertThat;

import com.twitterclone.TestcontainersConfiguration;
import com.twitterclone.user.UserSummary;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.JdbcTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

@JdbcTest
@Import({TestcontainersConfiguration.class, UserSearchRepository.class})
class UserSearchRepositoryTest {

    @Autowired
    private UserSearchRepository repository;

    @Autowired
    private NamedParameterJdbcTemplate jdbc;

    @Test
    void findsUsernamesAndDisplayNamesContainingTheTextIgnoringCase() {
        insertUser("xmaria", "Someone");
        insertUser("someone", "Rosa MARIA");
        insertUser("pedro", "Pedro");
        UUID viewer = insertUser("viewer", "Viewer");

        assertThat(usernames("Maria", viewer)).containsExactlyInAnyOrder("xmaria", "someone");
    }

    @Test
    void putsTheExactUsernameFirstThenPrefixesThenTheRestAlphabetically() {
        insertUser("carlana", "Carl");
        insertUser("bob_ana", "Bob");
        insertUser("zed", "Ana Z");
        insertUser("anabel", "Belle");
        insertUser("ana", "Ana");
        insertUser("dan", "Dan");

        assertThat(usernames("ana", insertUser("viewer", "Viewer")))
                .containsExactly("ana", "anabel", "zed", "bob_ana", "carlana");
    }

    @Test
    void underscoreMatchesOnlyAnUnderscore() {
        insertUser("ana_b", "Ana");
        insertUser("anaxb", "Ana");

        assertThat(usernames("a_b", insertUser("viewer", "Viewer"))).containsExactly("ana_b");
    }

    @Test
    void percentAndBackslashMatchOnlyThemselves() {
        insertUser("someone", "100% real");
        insertUser("other", "back\\slash");
        insertUser("plain", "Plain");
        UUID viewer = insertUser("viewer", "Viewer");

        assertThat(usernames("%", viewer)).containsExactly("someone");
        assertThat(usernames("\\", viewer)).containsExactly("other");
    }

    @Test
    void tellsWhetherTheViewerFollowsEachUser() {
        UUID ana = insertUser("ana", "Ana");
        insertUser("anabel", "Belle");
        UUID viewer = insertUser("viewer", "Viewer");
        jdbc.update(
                "INSERT INTO follows (follower_id, followee_id) VALUES (:viewer, :ana)",
                Map.of("viewer", viewer, "ana", ana));

        assertThat(repository.search("ana", viewer, 20))
                .containsExactly(
                        new UserSummary("ana", "Ana", "", true), new UserSummary("anabel", "Belle", "", false));
    }

    @Test
    void returnsAtMostTheLimit() {
        insertUser("ana1", "Ana");
        insertUser("ana2", "Ana");
        insertUser("ana3", "Ana");

        assertThat(usernames("ana", insertUser("viewer", "Viewer"))).hasSize(3);
        assertThat(repository.search("ana", UUID.randomUUID(), 2)).hasSize(2);
    }

    @Test
    void isEmptyWhenNothingMatches() {
        insertUser("ana", "Ana");

        assertThat(repository.search("zzz", UUID.randomUUID(), 20)).isEmpty();
    }

    private List<String> usernames(String text, UUID viewer) {
        return repository.search(text, viewer, 20).stream()
                .map(UserSummary::username)
                .toList();
    }

    private UUID insertUser(String username, String displayName) {
        return jdbc.queryForObject(
                """
                INSERT INTO users (email, username, display_name, password_hash)
                VALUES (:email, :username, :displayName, 'hash')
                RETURNING id
                """,
                Map.of("email", username + "@example.com", "username", username, "displayName", displayName),
                UUID.class);
    }
}
