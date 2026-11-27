package com.caseintake.llm;

import java.time.Duration;
import java.util.Random;
import java.util.concurrent.Callable;

public final class RetryPolicy {
    private final int maxAttempts;
    private final Duration base;
    private final Duration cap;
    private final Sleeper sleeper;
    private final Random random;

    public RetryPolicy(int maxAttempts, Duration base, Duration cap, Sleeper sleeper, Random random) {
        this.maxAttempts = maxAttempts;
        this.base = base;
        this.cap = cap;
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
                if (e.retryAfter().isPresent() && e.retryAfter().get().compareTo(delay) > 0) {
                    delay = e.retryAfter().get();
                }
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
