package com.twitterclone.common.config;

import java.util.List;

/** Startup stopped because of the listed configuration problems. */
public class InvalidConfigurationException extends RuntimeException {

    private final List<String> problems;

    InvalidConfigurationException(List<String> problems) {
        super("Invalid configuration: " + String.join(", ", problems));
        this.problems = List.copyOf(problems);
    }

    public List<String> getProblems() {
        return problems;
    }
}
