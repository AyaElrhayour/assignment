package com.caseintake.llm;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

public final class AnthropicProvider implements LlmProvider {
    public static final String KEY_VARIABLE = "ANTHROPIC_API_KEY";
    private static final String API_VERSION = "2023-06-01";
    private static final int MAX_ERROR_BODY = 500;
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final LlmProperties props;
    private final String apiKey;
    private final RestClient client;
    private final RateLimiter limiter;
    private final RetryPolicy retry;

    public AnthropicProvider(LlmProperties props, String apiKey, RestClient client, RateLimiter limiter,
            RetryPolicy retry) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new LlmException(KEY_VARIABLE + " is not set; live mode needs it (replay mode does not).");
        }
        this.props = props;
        this.apiKey = apiKey;
        this.client = client;
        this.limiter = limiter;
        this.retry = retry;
    }

    public static AnthropicProvider create(LlmProperties props, String apiKey) {
        HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(30)).build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(http);
        factory.setReadTimeout(props.timeout());
        return new AnthropicProvider(props, apiKey,
                RestClient.builder().requestFactory(factory).build(),
                new RateLimiter(props.requestsPerMinute(), Clock.systemUTC(), Sleeper.REAL),
                new RetryPolicy(props.maxAttempts(), Duration.ofSeconds(2), Duration.ofSeconds(60), Sleeper.REAL,
                        new Random()));
    }

    @Override
    public String id() {
        return props.providerId();
    }

    @Override
    public LlmResponse complete(LlmRequest request) {
        ObjectNode body = body(request);
        AtomicInteger attempts = new AtomicInteger();
        JsonNode response = retry.run(() -> {
            attempts.incrementAndGet();
            limiter.acquire();
            return send(body);
        });
        String model = props.provider() + "/" + response.path("model").asText(props.model());
        return new LlmResponse(model, toolInput(response, request.tool()),
                body, response, attempts.get());
    }

    /**
     * No forced tool_choice and no temperature: current models reject both with a 400. The system prompt says to
     * answer only through the tool, and a reply without the call fails below.
     */
    private ObjectNode body(LlmRequest request) {
        ObjectNode body = MAPPER.createObjectNode();
        body.put("model", props.model());
        body.put("max_tokens", props.maxTokens());
        body.put("system", request.system());
        body.putArray("messages").addObject().put("role", "user").put("content", request.user());
        ObjectNode tool = body.putArray("tools").addObject();
        tool.put("name", request.tool().name());
        tool.put("description", request.tool().description());
        tool.set("input_schema", request.tool().inputSchema());
        body.putObject("tool_choice").put("type", "auto").put("disable_parallel_tool_use", true);
        return body;
    }

    private JsonNode send(ObjectNode body) {
        try {
            return client.post()
                    .uri(props.baseUrl() + "/v1/messages")
                    .header("x-api-key", apiKey)
                    .header("anthropic-version", API_VERSION)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(MAPPER.writeValueAsString(body))
                    .exchange((req, res) -> {
                        String text = new String(res.getBody().readAllBytes(), StandardCharsets.UTF_8);
                        HttpStatusCode status = res.getStatusCode();
                        if (status.is2xxSuccessful()) {
                            return MAPPER.readTree(text);
                        }
                        String detail = "HTTP " + status.value() + ": " + abbreviate(text);
                        if (isRetryable(status.value())) {
                            throw new RetryableException(detail, retryAfter(res.getHeaders().getFirst("retry-after")));
                        }
                        throw new LlmException(detail);
                    });
        } catch (ResourceAccessException e) {
            throw new RetryableException("network error: " + e.getMessage(), e);
        } catch (JsonProcessingException e) {
            throw new LlmException("cannot serialise request", e);
        }
    }

    private static JsonNode toolInput(JsonNode response, ToolSpec tool) {
        String stop = response.path("stop_reason").asText();
        if ("refusal".equals(stop)) {
            throw new LlmException("model refused the request");
        }
        if ("max_tokens".equals(stop)) {
            throw new LlmException("model output hit max_tokens before the tool call was complete");
        }
        for (JsonNode block : response.path("content")) {
            if ("tool_use".equals(block.path("type").asText()) && tool.name().equals(block.path("name").asText())) {
                return block.path("input");
            }
        }
        throw new LlmException("model did not call the tool");
    }

    private static boolean isRetryable(int status) {
        return status == 408 || status == 429 || status == 529 || status >= 500;
    }

    private static Duration retryAfter(String header) {
        if (header == null) {
            return null;
        }
        try {
            return Duration.ofSeconds(Long.parseLong(header.trim()));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String abbreviate(String s) {
        return s.length() <= MAX_ERROR_BODY ? s : s.substring(0, MAX_ERROR_BODY) + "...";
    }
}
