package com.caseintake.llm;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.ConfigurationPropertySources;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.io.ClassPathResource;

class LlmPropertiesTest {

    @Test
    void defaultsComeFromApplicationYml() throws Exception {
        StandardEnvironment env = new StandardEnvironment();
        new YamlPropertySourceLoader().load("app", new ClassPathResource("application.yml"))
                .forEach(env.getPropertySources()::addLast);

        LlmProperties p = Binder.get(env).bind("caseintake.llm", LlmProperties.class).get();

        assertThat(p.provider()).isEqualTo("anthropic");
        assertThat(p.model()).isEqualTo("claude-sonnet-5-5");
        assertThat(p.baseUrl()).isEqualTo("https://api.anthropic.com");
        assertThat(p.maxTokens()).isEqualTo(16000);
        assertThat(p.requestsPerMinute()).isEqualTo(20);
        assertThat(p.maxAttempts()).isEqualTo(5);
        assertThat(p.timeout()).isEqualTo(Duration.ofSeconds(300));
        assertThat(ConfigurationPropertySources.get(env)).isNotNull();
    }

    @Test
    void providerIdNamesProviderAndModel() {
        LlmProperties p = new LlmProperties("anthropic", "m-1", "http://x", 10, 1, 1, Duration.ofSeconds(1));

        assertThat(p.providerId()).isEqualTo("anthropic/m-1");
    }
}
