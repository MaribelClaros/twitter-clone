package com.twitterclone.seed;

import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.stereotype.Component;

/** Loads the demo content at startup when {@code APP_SEED_ENABLED} is true. Runs after Flyway migrations. */
@Component
@ConditionalOnBooleanProperty("app.seed.enabled")
class SeedRunner implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(SeedRunner.class);

    private final SeedService seedService;

    SeedRunner(SeedService seedService) {
        this.seedService = seedService;
    }

    @Override
    public void run(String... args) {
        if (seedService.seedIfEmpty(Instant.now())) {
            log.info("Demo data loaded. Log in as {}", DemoDataGenerator.DEMO_EMAIL);
        } else {
            log.info("Demo data skipped because the database already has users");
        }
    }
}
