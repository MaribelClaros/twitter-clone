package com.twitterclone.common.config;

import java.util.stream.Collectors;
import org.springframework.boot.diagnostics.AbstractFailureAnalyzer;
import org.springframework.boot.diagnostics.FailureAnalysis;

/**
 * Prints configuration problems as a short "APPLICATION FAILED TO START" report instead of a stack trace. Registered in
 * {@code META-INF/spring.factories}.
 */
public class InvalidConfigurationFailureAnalyzer extends AbstractFailureAnalyzer<InvalidConfigurationException> {

    @Override
    protected FailureAnalysis analyze(Throwable rootFailure, InvalidConfigurationException cause) {
        String description = cause.getProblems().stream()
                .map(problem -> "    - " + problem)
                .collect(Collectors.joining(
                        System.lineSeparator(), "Missing or invalid configuration:" + System.lineSeparator(), ""));
        String action = "Set these environment variables, or copy .env.example to .env at the repository root and"
                + " fill it in. .env.example describes every variable.";
        return new FailureAnalysis(description, action, cause);
    }
}
