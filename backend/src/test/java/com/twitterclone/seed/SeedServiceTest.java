package com.twitterclone.seed;

import static org.assertj.core.api.Assertions.assertThat;

import com.twitterclone.TestcontainersConfiguration;
import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.JdbcTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

@JdbcTest
@Import({TestcontainersConfiguration.class, SeedService.class, SeedRepository.class, BCryptPasswordEncoder.class})
class SeedServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-17T12:00:00Z");

    @Autowired
    private SeedService seedService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private NamedParameterJdbcTemplate jdbc;

    @Test
    void loadsTheWholeDemoIntoAnEmptyDatabase() {
        DemoData data = DemoDataGenerator.generate(SeedService.SEED, NOW);

        assertThat(seedService.seedIfEmpty(NOW)).isTrue();

        assertThat(count("users")).isEqualTo(data.users().size());
        assertThat(count("tweets")).isEqualTo(data.tweets().size());
        assertThat(count("follows")).isEqualTo(data.follows().size());
        assertThat(count("likes")).isEqualTo(data.likes().size());
    }

    @Test
    void keepsTheGeneratedDates() {
        seedService.seedIfEmpty(NOW);

        Instant newest = jdbc.queryForObject("SELECT max(created_at) FROM tweets", Map.of(), Instant.class);
        Instant newestExpected = DemoDataGenerator.generate(SeedService.SEED, NOW).tweets().stream()
                .map(DemoData.Tweet::createdAt)
                .max(Instant::compareTo)
                .orElseThrow();
        assertThat(newest).isEqualTo(newestExpected);
    }

    @Test
    void theDemoUserCanLogInWithTheDemoPassword() {
        seedService.seedIfEmpty(NOW);

        String hash = jdbc.queryForObject(
                "SELECT password_hash FROM users WHERE email = 'demo@flock.dev'", Map.of(), String.class);
        assertThat(passwordEncoder.matches(SeedService.DEMO_PASSWORD, hash)).isTrue();
    }

    @Test
    void runningAgainChangesNothing() {
        seedService.seedIfEmpty(NOW);
        int tweets = count("tweets");

        assertThat(seedService.seedIfEmpty(NOW.plusSeconds(3600))).isFalse();

        assertThat(count("tweets")).isEqualTo(tweets);
    }

    @Test
    void doesNothingWhenRealUsersExist() {
        jdbc.update("""
                INSERT INTO users (email, username, display_name, password_hash)
                VALUES ('ana@example.com', 'ana', 'Ana', 'hash')
                """, Map.of());

        assertThat(seedService.seedIfEmpty(NOW)).isFalse();

        assertThat(count("users")).isEqualTo(1);
        assertThat(count("tweets")).isZero();
    }

    private int count(String table) {
        // The table name is one of the constants above, never input
        return jdbc.queryForObject("SELECT count(*) FROM " + table, Map.of(), Integer.class);
    }
}
