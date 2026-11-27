package com.caseintake.llm;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.io.ClassPathResource;

@ConfigurationProperties(LlmProperties.PREFIX)
public record LlmProperties(String provider, String model, String baseUrl, int maxTokens, int requestsPerMinute,
                            int maxAttempts, Duration timeout) {

    static final String PREFIX = "caseintake.llm";

    /** Defaults from application.yml; system properties and environment variables override them. */
    public static LlmProperties load(ConfigurableEnvironment env) {
        try {
            new YamlPropertySourceLoader().load("application.yml", new ClassPathResource("application.yml"))
                    .forEach(env.getPropertySources()::addLast);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return Binder.get(env).bind(PREFIX, LlmProperties.class)
                .orElseThrow(() -> new IllegalStateException("no " + PREFIX + " settings in application.yml"));
    }

    public String providerId() {
        return provider + "/" + model;
    }
}
