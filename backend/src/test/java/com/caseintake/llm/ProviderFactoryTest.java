package com.caseintake.llm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ProviderFactoryTest {
    private static final LlmProperties ANTHROPIC = new LlmProperties("anthropic", "claude-x",
            "https://api.example.test", 100, 10, 2, Duration.ofSeconds(5));

    @TempDir
    Path fixtures;

    @Test
    void replayNeedsNoKey() {
        LlmProvider p = ProviderFactory.create(ANTHROPIC, ProviderFactory.Mode.REPLAY, fixtures, "pv", Map.of());

        assertThat(p).isInstanceOf(ReplayProvider.class);
    }

    @Test
    void liveRecordsThroughTheConfiguredProvider() {
        LlmProvider p = ProviderFactory.create(ANTHROPIC, ProviderFactory.Mode.LIVE, fixtures, "pv",
                Map.of("ANTHROPIC_API_KEY", "test-key-value-not-secret"));

        assertThat(p).isInstanceOf(RecordingProvider.class);
        assertThat(p.id()).isEqualTo("anthropic/claude-x");
    }

    @Test
    void liveWithoutAKeyFailsNamingTheVariable() {
        assertThatThrownBy(() -> ProviderFactory.create(ANTHROPIC, ProviderFactory.Mode.LIVE, fixtures, "pv",
                Map.of())).isInstanceOf(LlmException.class).hasMessageContaining("ANTHROPIC_API_KEY");
    }

    @Test
    void geminiIsAConfigurationChangeWithItsOwnKey() {
        LlmProperties gemini = new LlmProperties("gemini", "gemini-x", "https://gl.example.test", 100, 10, 2,
                Duration.ofSeconds(5));

        LlmProvider p = ProviderFactory.create(gemini, ProviderFactory.Mode.LIVE, fixtures, "pv",
                Map.of("GEMINI_API_KEY", "test-gemini-key-not-secret"));

        assertThat(p).isInstanceOf(RecordingProvider.class);
        assertThat(p.id()).isEqualTo("gemini/gemini-x");
        assertThatThrownBy(() -> ProviderFactory.create(gemini, ProviderFactory.Mode.LIVE, fixtures, "pv",
                Map.of("ANTHROPIC_API_KEY", "x"))).hasMessageContaining("GEMINI_API_KEY");
    }

    @Test
    void unknownProviderFails() {
        LlmProperties other = new LlmProperties("acme", "m", "u", 1, 1, 1, Duration.ofSeconds(1));

        assertThatThrownBy(() -> ProviderFactory.create(other, ProviderFactory.Mode.LIVE, fixtures, "pv",
                Map.of())).isInstanceOf(LlmException.class).hasMessageContaining("acme");
    }
}
