package com.caseintake.llm;

import java.time.Duration;

@FunctionalInterface
public interface Sleeper {
    Sleeper REAL = d -> {
        try {
            Thread.sleep(d);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new LlmException("interrupted while waiting", e);
        }
    };

    void sleep(Duration d);
}
