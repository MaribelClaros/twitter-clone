package com.twitterclone.common.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.boot.diagnostics.FailureAnalysis;

class InvalidConfigurationFailureAnalyzerTest {

    @Test
    void describesEveryProblemAndPointsToTheExampleFile() {
        InvalidConfigurationException failure =
                new InvalidConfigurationException(List.of("DB_URL is required", "DB_USER is required"));

        FailureAnalysis analysis = new InvalidConfigurationFailureAnalyzer().analyze(failure);

        assertThat(analysis.getDescription())
                .isEqualTo(String.join(
                        System.lineSeparator(),
                        "Missing or invalid configuration:",
                        "    - DB_URL is required",
                        "    - DB_USER is required"));
        assertThat(analysis.getAction()).contains(".env.example");
        assertThat(analysis.getCause()).isSameAs(failure);
    }
}
