package com.caseintake.llm;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class JsonPostTest {

    @Test
    void readsDelaysInSecondsWithOrWithoutUnit() {
        assertThat(JsonPost.seconds("3")).isEqualTo(Duration.ofSeconds(3));
        assertThat(JsonPost.seconds("33s")).isEqualTo(Duration.ofSeconds(33));
        assertThat(JsonPost.seconds("1.5s")).isEqualTo(Duration.ofMillis(1500));
        assertThat(JsonPost.seconds("Wed, 21 Oct 2026 07:28:00 GMT")).isNull();
        assertThat(JsonPost.seconds(null)).isNull();
    }

    @Test
    void treatsRateLimitsTimeoutsAndServerErrorsAsTransient() {
        assertThat(JsonPost.isTransient(429)).isTrue();
        assertThat(JsonPost.isTransient(408)).isTrue();
        assertThat(JsonPost.isTransient(503)).isTrue();
        assertThat(JsonPost.isTransient(529)).isTrue();
        assertThat(JsonPost.isTransient(400)).isFalse();
        assertThat(JsonPost.isTransient(403)).isFalse();
    }
}
