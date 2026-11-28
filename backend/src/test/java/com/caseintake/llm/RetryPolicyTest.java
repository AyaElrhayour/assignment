package com.caseintake.llm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.time.Duration;
import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class RetryPolicyTest {
    private final RecordingSleeper sleeper = new RecordingSleeper();
    private final RetryPolicy policy = new RetryPolicy(4, Duration.ofSeconds(1), Duration.ofSeconds(8), sleeper,
            new Random(7));

    @Test
    void successOnFirstTryDoesNotSleep() {
        assertThat(policy.run(() -> "ok")).isEqualTo("ok");
        assertThat(sleeper.sleeps).isEmpty();
    }

    @Test
    void retryableFailureIsRetriedWithBackoff() {
        AtomicInteger calls = new AtomicInteger();

        String result = policy.run(() -> {
            if (calls.incrementAndGet() < 3) {
                throw new RetryableException("overloaded");
            }
            return "ok";
        });

        assertThat(result).isEqualTo("ok");
        assertThat(calls).hasValue(3);
        assertThat(sleeper.sleeps).hasSize(2);
        assertThat(sleeper.sleeps.get(0)).isBetween(Duration.ofMillis(500), Duration.ofSeconds(1));
        assertThat(sleeper.sleeps.get(1)).isBetween(Duration.ofSeconds(1), Duration.ofSeconds(2));
    }

    @Test
    void retryAfterIsAFloorForTheDelay() {
        AtomicInteger calls = new AtomicInteger();

        policy.run(() -> {
            if (calls.incrementAndGet() == 1) {
                throw new RetryableException("rate limited", Duration.ofSeconds(3));
            }
            return "ok";
        });

        assertThat(sleeper.sleeps).hasSize(1);
        assertThat(sleeper.sleeps.get(0)).isGreaterThanOrEqualTo(Duration.ofSeconds(3));
    }

    @Test
    void retryAfterBeyondTheLimitFailsFastInsteadOfWaiting() {
        RetryPolicy bounded = new RetryPolicy(4, Duration.ofSeconds(1), Duration.ofSeconds(8), Duration.ofMinutes(2),
                sleeper, new Random(7));
        AtomicInteger calls = new AtomicInteger();

        assertThatThrownBy(() -> bounded.run(() -> {
            calls.incrementAndGet();
            throw new RetryableException("HTTP 429: quota", Duration.ofHours(3));
        })).isInstanceOf(LlmException.class).hasMessageContaining("asked to wait 10800s")
                .hasMessageContaining("HTTP 429: quota");
        assertThat(calls).hasValue(1);
        assertThat(sleeper.sleeps).isEmpty();
    }

    @Test
    void retryAfterWithinTheLimitIsHonoured() {
        RetryPolicy bounded = new RetryPolicy(4, Duration.ofSeconds(1), Duration.ofSeconds(8), Duration.ofMinutes(2),
                sleeper, new Random(7));
        AtomicInteger calls = new AtomicInteger();

        bounded.run(() -> {
            if (calls.incrementAndGet() == 1) {
                throw new RetryableException("HTTP 429", Duration.ofSeconds(90));
            }
            return "ok";
        });

        assertThat(sleeper.sleeps).containsExactly(Duration.ofSeconds(90));
    }

    @Test
    void backoffIsCapped() {
        RetryPolicy many = new RetryPolicy(8, Duration.ofSeconds(1), Duration.ofSeconds(4), sleeper, new Random(1));

        assertThatThrownBy(() -> many.run(() -> {
            throw new RetryableException("overloaded");
        })).isInstanceOf(LlmException.class);

        assertThat(sleeper.sleeps).hasSize(7).allSatisfy(d -> assertThat(d).isLessThanOrEqualTo(Duration.ofSeconds(4)));
    }

    @Test
    void givesUpAfterMaxAttemptsWithTheLastCause() {
        AtomicInteger calls = new AtomicInteger();
        RetryableException last = new RetryableException("still overloaded");

        assertThatThrownBy(() -> policy.run(() -> {
            calls.incrementAndGet();
            throw last;
        })).isInstanceOf(LlmException.class).hasMessageContaining("4 attempts").hasCause(last);
        assertThat(calls).hasValue(4);
        assertThat(sleeper.sleeps).hasSize(3);
    }

    @Test
    void nonRetryableLlmExceptionIsNotRetried() {
        AtomicInteger calls = new AtomicInteger();
        LlmException bad = new LlmException("400 bad request");

        assertThatThrownBy(() -> policy.run(() -> {
            calls.incrementAndGet();
            throw bad;
        })).isSameAs(bad);
        assertThat(calls).hasValue(1);
    }

    @Test
    void otherExceptionsAreWrappedWithoutRetry() {
        AtomicInteger calls = new AtomicInteger();

        assertThatThrownBy(() -> policy.run(() -> {
            calls.incrementAndGet();
            throw new IOException("disk");
        })).isInstanceOf(LlmException.class).hasCauseInstanceOf(IOException.class);
        assertThat(calls).hasValue(1);
    }

    @Test
    void retryableExceptionCarriesItsRetryAfter() {
        assertThat(new RetryableException("x", Duration.ofSeconds(2)).retryAfter()).contains(Duration.ofSeconds(2));
        assertThat(new RetryableException("x").retryAfter()).isEmpty();
    }
}
