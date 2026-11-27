package com.caseintake.llm;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("caseintake.llm")
public record LlmProperties(String provider, String model, String baseUrl, int maxTokens, int requestsPerMinute,
                            int maxAttempts, Duration timeout) {

    public String providerId() {
        return provider + "/" + model;
    }
}
