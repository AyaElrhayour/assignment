package com.caseintake.llm;

import java.time.Clock;
import java.time.Duration;

/** Token bucket: a burst of up to {@code perMinute} calls, then one call per {@code 60s / perMinute}. */
public final class RateLimiter {
    private final double capacity;
    private final double tokensPerMilli;
    private final Clock clock;
    private final Sleeper sleeper;
    private double tokens;
    private long last;

    public RateLimiter(int perMinute, Clock clock, Sleeper sleeper) {
        if (perMinute <= 0) {
            throw new IllegalArgumentException("requests per minute must be positive: " + perMinute);
        }
        this.capacity = perMinute;
        this.tokensPerMilli = perMinute / 60_000.0;
        this.clock = clock;
        this.sleeper = sleeper;
        this.tokens = perMinute;
        this.last = clock.millis();
    }

    public synchronized void acquire() {
        refill();
        if (tokens < 1) {
            sleeper.sleep(Duration.ofMillis((long) Math.ceil((1 - tokens) / tokensPerMilli)));
            refill();
        }
        tokens = Math.max(0, tokens - 1);
    }

    private void refill() {
        long now = clock.millis();
        tokens = Math.min(capacity, tokens + (now - last) * tokensPerMilli);
        last = now;
    }
}
