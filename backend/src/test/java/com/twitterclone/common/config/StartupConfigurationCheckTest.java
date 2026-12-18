package com.twitterclone.common.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.SpringApplication;
import org.springframework.mock.env.MockEnvironment;

class StartupConfigurationCheckTest {

    private static final Map<String, String> VALID = Map.of(
            "DB_URL", "jdbc:postgresql://localhost:5432/twitter_clone",
            "DB_USER", "twitter_clone",
            "DB_PASSWORD", "secret-password");

    @Test
    void acceptsTheRequiredSettingsAlone() {
        assertThat(problems(VALID)).isEmpty();
    }

    @Test
    void acceptsValidOptionalSettings() {
        assertThat(problems(with("SERVER_PORT", "8080"))).isEmpty();
        assertThat(problems(with("SESSION_COOKIE_SECURE", "FALSE"))).isEmpty();
        assertThat(problems(with("APP_SEED_ENABLED", "true"))).isEmpty();
        assertThat(problems(with("FORWARD_HEADERS_STRATEGY", "native"))).isEmpty();
        assertThat(problems(with("FORWARD_HEADERS_STRATEGY", "NONE"))).isEmpty();
    }

    @Test
    void listsEveryMissingRequiredSettingAtOnce() {
        assertThat(problems(Map.of()))
                .containsExactly("DB_URL is required", "DB_USER is required", "DB_PASSWORD is required");
    }

    @Test
    void treatsBlankAsMissing() {
        assertThat(problems(with("DB_USER", "  "))).containsExactly("DB_USER is required");
    }

    @Test
    void rejectsAUrlThatIsNotForPostgresql() {
        assertThat(problems(with("DB_URL", "postgres://localhost:5432/twitter_clone")))
                .containsExactly("DB_URL must start with jdbc:postgresql://");
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "0", "65536", "-1", ""})
    void rejectsAPortOutOfRange(String port) {
        assertThat(problems(with("SERVER_PORT", port)))
                .containsExactly("SERVER_PORT must be a number between 1 and 65535");
    }

    @ParameterizedTest
    @ValueSource(strings = {"yes", "1", ""})
    void rejectsASecureCookieFlagThatIsNotABoolean(String value) {
        assertThat(problems(with("SESSION_COOKIE_SECURE", value)))
                .containsExactly("SESSION_COOKIE_SECURE must be true or false");
    }

    @ParameterizedTest
    @ValueSource(strings = {"framework", "true", ""})
    void rejectsAnUnsupportedForwardHeadersStrategy(String value) {
        assertThat(problems(with("FORWARD_HEADERS_STRATEGY", value)))
                .containsExactly("FORWARD_HEADERS_STRATEGY must be none or native");
    }

    @ParameterizedTest
    @ValueSource(strings = {"yes", "on", ""})
    void rejectsASeedFlagThatIsNotABoolean(String value) {
        assertThat(problems(with("APP_SEED_ENABLED", value))).containsExactly("APP_SEED_ENABLED must be true or false");
    }

    @Test
    void neverIncludesTheValues() {
        Map<String, String> settings = new HashMap<>(VALID);
        settings.put("DB_URL", "postgres://admin:hunter2@db/x");
        settings.put("SERVER_PORT", "hunter2");

        assertThat(String.join(" ", problems(settings))).doesNotContain("hunter2");
    }

    @Test
    void stopsStartupWhenSomethingIsWrong() {
        MockEnvironment environment = new MockEnvironment().withProperty("DB_USER", "twitter_clone");

        assertThatThrownBy(() ->
                        new StartupConfigurationCheck().postProcessEnvironment(environment, new SpringApplication()))
                .isInstanceOf(InvalidConfigurationException.class)
                .extracting(ex -> ((InvalidConfigurationException) ex).getProblems())
                .isEqualTo(List.of("DB_URL is required", "DB_PASSWORD is required"));
    }

    @Test
    void letsStartupContinueWhenEverythingIsValid() {
        MockEnvironment environment = new MockEnvironment();
        VALID.forEach(environment::setProperty);

        assertThatNoException()
                .isThrownBy(() ->
                        new StartupConfigurationCheck().postProcessEnvironment(environment, new SpringApplication()));
    }

    private static Map<String, String> with(String name, String value) {
        Map<String, String> settings = new HashMap<>(VALID);
        settings.put(name, value);
        return settings;
    }

    private static List<String> problems(Map<String, String> settings) {
        return StartupConfigurationCheck.problems(settings::get);
    }
}
