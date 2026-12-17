package com.twitterclone.seed;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class SeedRunnerTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withBean(SeedService.class, () -> mock(SeedService.class))
            .withUserConfiguration(SeedRunner.class);

    @Test
    void isOffByDefault() {
        contextRunner.run(context -> assertThat(context).doesNotHaveBean(SeedRunner.class));
    }

    @Test
    void isOffWhenDisabled() {
        contextRunner
                .withPropertyValues("app.seed.enabled=false")
                .run(context -> assertThat(context).doesNotHaveBean(SeedRunner.class));
    }

    @Test
    void seedsWhenEnabled() {
        contextRunner.withPropertyValues("app.seed.enabled=true").run(context -> {
            context.getBean(SeedRunner.class).run();

            verify(context.getBean(SeedService.class)).seedIfEmpty(any());
        });
    }

    @Test
    void skipsWhenTheDatabaseAlreadyHasUsers() {
        contextRunner.withPropertyValues("app.seed.enabled=true").run(context -> {
            SeedService seedService = context.getBean(SeedService.class);
            when(seedService.seedIfEmpty(any())).thenReturn(false);

            context.getBean(SeedRunner.class).run();

            verify(seedService).seedIfEmpty(any());
        });
    }
}
