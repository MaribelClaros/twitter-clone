package com.twitterclone.common.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.bucket4j.TimeMeter;
import java.time.Duration;
import org.junit.jupiter.api.Test;

class RateLimiterTest {

    private final FakeTimeMeter time = new FakeTimeMeter();
    private final RateLimiter limiter = new RateLimiter(3, Duration.ofMinutes(3), time);

    @Test
    void allowsUpToCapacityThenRejects() {
        consumeTimes("key", 3);

        assertThatThrownBy(() -> limiter.consume("key")).isInstanceOf(RateLimitExceededException.class);
    }

    @Test
    void tellsHowLongToWaitForTheNextEvent() {
        consumeTimes("key", 3);

        // 3 events per 3 minutes refill one event every minute
        assertThatThrownBy(() -> limiter.consume("key"))
                .isInstanceOfSatisfying(
                        RateLimitExceededException.class,
                        ex -> assertThat(ex.getRetryAfter()).isEqualTo(Duration.ofMinutes(1)));
    }

    @Test
    void refillsOverTime() {
        consumeTimes("key", 3);

        time.advance(Duration.ofMinutes(1));

        assertThatCode(() -> limiter.consume("key")).doesNotThrowAnyException();
        assertThatThrownBy(() -> limiter.consume("key")).isInstanceOf(RateLimitExceededException.class);
    }

    @Test
    void keysAreIndependent() {
        consumeTimes("first", 3);

        assertThatCode(() -> limiter.consume("second")).doesNotThrowAnyException();
    }

    @Test
    void checkDoesNotTakeAnEvent() {
        for (int i = 0; i < 10; i++) {
            limiter.check("key");
        }

        assertThatCode(() -> consumeTimes("key", 3)).doesNotThrowAnyException();
    }

    @Test
    void checkFailsOnceRecordedEventsReachCapacity() {
        for (int i = 0; i < 3; i++) {
            limiter.record("key");
        }

        assertThatThrownBy(() -> limiter.check("key")).isInstanceOf(RateLimitExceededException.class);
    }

    @Test
    void recordNeverFailsEvenWithoutEventsLeft() {
        assertThatCode(() -> {
                    for (int i = 0; i < 10; i++) {
                        limiter.record("key");
                    }
                })
                .doesNotThrowAnyException();
    }

    @Test
    void resetRestoresFullCapacity() {
        consumeTimes("key", 3);

        limiter.reset("key");

        assertThatCode(() -> consumeTimes("key", 3)).doesNotThrowAnyException();
    }

    private void consumeTimes(String key, int times) {
        for (int i = 0; i < times; i++) {
            limiter.consume(key);
        }
    }

    private static final class FakeTimeMeter implements TimeMeter {

        private long nanos;

        void advance(Duration duration) {
            nanos += duration.toNanos();
        }

        @Override
        public long currentTimeNanos() {
            return nanos;
        }

        @Override
        public boolean isWallClockBased() {
            return false;
        }
    }
}
