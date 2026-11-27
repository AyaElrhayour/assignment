package com.caseintake.llm;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.SystemEnvironmentPropertySource;
import org.springframework.core.env.StandardEnvironment;

class LlmPropertiesTest {

    @Test
    void defaultsComeFromApplicationYml() {
        LlmProperties p = LlmProperties.load(new StandardEnvironment());

        assertThat(p.provider()).isEqualTo("gemini");
        assertThat(p.model()).isEqualTo("gemini-3.6-flash");
        assertThat(p.baseUrl()).isEqualTo("https://generativelanguage.googleapis.com");
        assertThat(p.maxTokens()).isEqualTo(16000);
        assertThat(p.requestsPerMinute()).isEqualTo(5);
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
    void environmentVariablesOverrideWithEitherSpelling() {
        StandardEnvironment env = new StandardEnvironment();
        env.getPropertySources().replace(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME,
                new SystemEnvironmentPropertySource(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME,
                        Map.of("CASEINTAKE_LLM_MODEL", "claude-other", "CASEINTAKE_LLM_REQUESTS_PER_MINUTE", "3",
                                "CASEINTAKE_LLM_MAXTOKENS", "99")));

        LlmProperties p = LlmProperties.load(env);

        assertThat(p.model()).isEqualTo("claude-other");
        assertThat(p.requestsPerMinute()).isEqualTo(3);
        assertThat(p.maxTokens()).isEqualTo(99);
    }

    @Test
    void providerIdNamesProviderAndModel() {
        LlmProperties p = new LlmProperties("anthropic", "m-1", "http://x", 10, 1, 1, Duration.ofSeconds(1));

        assertThat(p.providerId()).isEqualTo("anthropic/m-1");
    }
}
