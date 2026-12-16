package com.twitterclone.common.ratelimit;

import java.time.Duration;

/** Mapped to 429 Too Many Requests with a Retry-After header. */
public class RateLimitExceededException extends RuntimeException {

    private final Duration retryAfter;

    public RateLimitExceededException(Duration retryAfter) {
        super("Rate limit exceeded");
        this.retryAfter = retryAfter;
    }

    public Duration getRetryAfter() {
        return retryAfter;
    }
}
