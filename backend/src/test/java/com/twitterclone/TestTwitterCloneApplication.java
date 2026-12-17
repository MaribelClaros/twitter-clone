package com.twitterclone;

import org.springframework.boot.SpringApplication;

/**
 * Runs the application against a throwaway PostgreSQL container, with {@code ./mvnw spring-boot:test-run}. The end to
 * end tests use it, so every run starts from an empty database and never touches the development one.
 */
public class TestTwitterCloneApplication {

    public static void main(String[] args) {
        SpringApplication.from(TwitterCloneApplication::main)
                .with(TestcontainersConfiguration.class)
                .run(args);
    }
}
