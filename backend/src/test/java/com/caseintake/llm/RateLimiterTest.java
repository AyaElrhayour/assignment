package com.caseintake.llm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class RateLimiterTest {
    private final RecordingSleeper clock = new RecordingSleeper();

    @Test
    void burstUpToTheLimitThenWaitsForOneSlot() {
        RateLimiter limiter = new RateLimiter(2, clock, clock);

        limiter.acquire();
        limiter.acquire();
        limiter.acquire();

        assertThat(clock.sleeps).hasSize(1);
        assertThat(clock.sleeps.get(0)).isBetween(Duration.ofSeconds(29), Duration.ofSeconds(30));
    }

    @Test
    void slotsRefillWithTime() {
        RateLimiter limiter = new RateLimiter(2, clock, clock);
        limiter.acquire();
        limiter.acquire();

        clock.sleep(Duration.ofSeconds(60));
        clock.sleeps.clear();
        limiter.acquire();
        limiter.acquire();

        assertThat(clock.sleeps).isEmpty();
    }

    @Test
    void sustainedCallsAreSpacedEvenly() {
        RateLimiter limiter = new RateLimiter(6, clock, clock);
        for (int i = 0; i < 9; i++) {
            limiter.acquire();
        }

        assertThat(clock.sleeps).hasSize(3).allSatisfy(d -> assertThat(d).isBetween(Duration.ofSeconds(9),
                Duration.ofSeconds(10)));
    }

    @Test
    void rejectsANonPositiveRate() {
        assertThatThrownBy(() -> new RateLimiter(0, clock, clock)).isInstanceOf(IllegalArgumentException.class);
    }
}
