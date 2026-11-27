package com.caseintake.llm;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;

class LlmPropertiesTest {

    @Test
    void defaultsComeFromApplicationYml() {
        LlmProperties p = LlmProperties.load(new StandardEnvironment());

        assertThat(p.provider()).isEqualTo("anthropic");
        assertThat(p.model()).isEqualTo("claude-sonnet-5-5");
        assertThat(p.baseUrl()).isEqualTo("https://api.anthropic.com");
        assertThat(p.maxTokens()).isEqualTo(16000);
        assertThat(p.requestsPerMinute()).isEqualTo(20);
        assertThat(p.maxAttempts()).isEqualTo(5);
        assertThat(p.timeout()).isEqualTo(Duration.ofSeconds(300));
    }

    @Test
    void environmentOverridesTheDefaults() {
        StandardEnvironment env = new StandardEnvironment();
        env.getPropertySources().addFirst(new MapPropertySource("test",
                Map.of("caseintake.llm.model", "claude-other", "caseintake.llm.requests-per-minute", "3")));

        LlmProperties p = LlmProperties.load(env);

        assertThat(p.model()).isEqualTo("claude-other");
        assertThat(p.requestsPerMinute()).isEqualTo(3);
        assertThat(p.maxTokens()).isEqualTo(16000);
    }

    @Test
    void providerIdNamesProviderAndModel() {
        LlmProperties p = new LlmProperties("anthropic", "m-1", "http://x", 10, 1, 1, Duration.ofSeconds(1));

        assertThat(p.providerId()).isEqualTo("anthropic/m-1");
    }
}
