package com.twitterclone.common.ratelimit;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.ConsumptionProbe;
import io.github.bucket4j.EstimationProbe;
import io.github.bucket4j.TimeMeter;
import java.time.Duration;

/**
 * Allows up to {@code capacity} events per key over {@code period}, refilled gradually. Buckets live in memory, so the
 * limits apply per application instance.
 */
public final class RateLimiter {

    // Bounds memory when many different keys show up, for example a flood of spoofed emails
    private static final long MAX_KEYS = 100_000;

    private final int capacity;
    private final Duration period;
    private final TimeMeter timeMeter;
    private final Cache<String, Bucket> buckets;

    public RateLimiter(int capacity, Duration period) {
        this(capacity, period, TimeMeter.SYSTEM_NANOTIME);
    }

    RateLimiter(int capacity, Duration period, TimeMeter timeMeter) {
        this.capacity = capacity;
        this.period = period;
        this.timeMeter = timeMeter;
        // A bucket left alone for a whole period is full again, so dropping it changes nothing
        this.buckets = Caffeine.newBuilder()
                .expireAfterAccess(period)
                .maximumSize(MAX_KEYS)
                .build();
    }

    /** Takes one event for the key, or fails if the key has no events left. */
    public void consume(String key) {
        ConsumptionProbe probe = bucket(key).tryConsumeAndReturnRemaining(1);
        if (!probe.isConsumed()) {
            throw new RateLimitExceededException(Duration.ofNanos(probe.getNanosToWaitForRefill()));
        }
    }

    /** Fails if the key has no events left, without taking one. */
    public void check(String key) {
        EstimationProbe probe = bucket(key).estimateAbilityToConsume(1);
        if (!probe.canBeConsumed()) {
            throw new RateLimitExceededException(Duration.ofNanos(probe.getNanosToWaitForRefill()));
        }
    }

    /** Takes one event for the key if there is one left. Never fails. */
    public void record(String key) {
        bucket(key).tryConsume(1);
    }

    public void reset(String key) {
        buckets.invalidate(key);
    }

    private Bucket bucket(String key) {
        return buckets.get(
                key,
                ignored -> Bucket.builder()
                        .addLimit(limit -> limit.capacity(capacity).refillGreedy(capacity, period))
                        .withCustomTimePrecision(timeMeter)
                        .build());
    }
}
