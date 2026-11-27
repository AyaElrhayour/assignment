package com.caseintake.llm;

import java.time.Duration;
import java.util.Optional;

public class RetryableException extends RuntimeException {
    private final Duration retryAfter;

    public RetryableException(String message) {
        this(message, (Duration) null);
    }

    public RetryableException(String message, Duration retryAfter) {
        super(message);
        this.retryAfter = retryAfter;
    }

    public RetryableException(String message, Throwable cause) {
        super(message, cause);
        this.retryAfter = null;
    }

    public Optional<Duration> retryAfter() {
        return Optional.ofNullable(retryAfter);
    }
}
