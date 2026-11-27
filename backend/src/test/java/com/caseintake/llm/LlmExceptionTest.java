package com.caseintake.llm;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class LlmExceptionTest {

    @Test
    void carriesMessage() {
        assertThat(new LlmException("model did not call the tool")).isInstanceOf(RuntimeException.class)
                .hasMessage("model did not call the tool");
    }

    @Test
    void carriesCause() {
        IllegalStateException cause = new IllegalStateException("boom");

        assertThat(new LlmException("call failed", cause)).hasMessage("call failed").hasCause(cause);
    }
}
