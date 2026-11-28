package com.caseintake.llm;

import java.time.Duration;
import java.util.Random;
import java.util.concurrent.Callable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class RetryPolicy {
    static final Duration DEFAULT_MAX_RETRY_AFTER = Duration.ofMinutes(2);
    private static final Logger LOG = LoggerFactory.getLogger(RetryPolicy.class);

    private final int maxAttempts;
    private final Duration base;
    private final Duration cap;
    private final Duration maxRetryAfter;
    private final Sleeper sleeper;
    private final Random random;

    public RetryPolicy(int maxAttempts, Duration base, Duration cap, Sleeper sleeper, Random random) {
        this(maxAttempts, base, cap, DEFAULT_MAX_RETRY_AFTER, sleeper, random);
    }

    /**
     * {@code maxRetryAfter} bounds the wait a provider may ask for: a longer one means a spent quota, so the call
     * fails now instead of sleeping for hours.
     */
    public RetryPolicy(int maxAttempts, Duration base, Duration cap, Duration maxRetryAfter, Sleeper sleeper,
            Random random) {
        this.maxAttempts = maxAttempts;
        this.base = base;
        this.cap = cap;
        this.maxRetryAfter = maxRetryAfter;
        this.sleeper = sleeper;
        this.random = random;
    }

    public <T> T run(Callable<T> call) {
        for (int attempt = 1; ; attempt++) {
            try {
                return call.call();
            } catch (RetryableException e) {
                if (attempt >= maxAttempts) {
                    throw new LlmException("gave up after " + attempt + " attempts: " + e.getMessage(), e);
                }
                Duration delay = backoff(attempt);
                if (e.retryAfter().isPresent()) {
                    Duration asked = e.retryAfter().get();
                    if (asked.compareTo(maxRetryAfter) > 0) {
                        throw new LlmException("provider asked to wait " + asked.toSeconds() + "s, more than "
                                + maxRetryAfter.toSeconds() + "s allowed: " + e.getMessage(), e);
                    }
                    if (asked.compareTo(delay) > 0) {
                        delay = asked;
                    }
                }
                LOG.warn("attempt {} of {} failed, retrying in {}s: {}", attempt, maxAttempts, delay.toSeconds(),
                        e.getMessage());
                sleeper.sleep(delay);
            } catch (LlmException e) {
                throw e;
            } catch (Exception e) {
                throw new LlmException("model call failed: " + e.getMessage(), e);
            }
        }
    }

    /** Exponential, capped, with "equal jitter": between half and all of the step. */
    private Duration backoff(int attempt) {
        long step = Math.min(cap.toMillis(), base.toMillis() << Math.min(attempt - 1, 30));
        return Duration.ofMillis(step / 2 + (long) (random.nextDouble() * (step - step / 2)));
    }
}
