package com.caseintake.llm;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.function.Function;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

/** One JSON POST to a model API: transient failures become {@link RetryableException}, others {@link LlmException}. */
final class JsonPost {
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final int MAX_ERROR_BODY = 500;

    private JsonPost() {}

    static JsonNode send(RestClient client, String url, Map<String, String> headers, ObjectNode body,
            Function<String, Duration> retryDelayFromBody) {
        try {
            String json = MAPPER.writeValueAsString(body);
            return client.post().uri(url).headers(h -> headers.forEach(h::set))
                    .contentType(MediaType.APPLICATION_JSON).body(json)
                    .exchange((req, res) -> {
                        String text = new String(res.getBody().readAllBytes(), StandardCharsets.UTF_8);
                        HttpStatusCode status = res.getStatusCode();
                        if (status.is2xxSuccessful()) {
                            return MAPPER.readTree(text);
                        }
                        String detail = "HTTP " + status.value() + ": " + abbreviate(text);
                        if (isTransient(status.value())) {
                            Duration delay = seconds(res.getHeaders().getFirst("retry-after"));
                            throw new RetryableException(detail, delay != null ? delay : retryDelayFromBody.apply(text));
                        }
                        throw new LlmException(detail);
                    });
        } catch (ResourceAccessException e) {
            throw new RetryableException("network error: " + e.getMessage(), e);
        } catch (JsonProcessingException e) {
            throw new LlmException("cannot serialise request", e);
        }
    }

    static boolean isTransient(int status) {
        return status == 408 || status == 429 || status >= 500;
    }

    static Duration seconds(String value) {
        if (value == null) {
            return null;
        }
        try {
            return Duration.ofMillis((long) Math.ceil(Double.parseDouble(value.trim().replaceAll("s$", "")) * 1000));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String abbreviate(String s) {
        return s.length() <= MAX_ERROR_BODY ? s : s.substring(0, MAX_ERROR_BODY) + "...";
    }
}
