package com.caseintake.llm;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.net.http.HttpClient;
import java.time.Clock;
import java.time.Duration;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

public final class GeminiProvider implements LlmProvider {
    public static final String KEY_VARIABLE = "GEMINI_API_KEY";
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final LlmProperties props;
    private final String apiKey;
    private final RestClient client;
    private final RateLimiter limiter;
    private final RetryPolicy retry;

    public GeminiProvider(LlmProperties props, String apiKey, RestClient client, RateLimiter limiter,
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

    public static GeminiProvider create(LlmProperties props, String apiKey) {
        HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(30)).build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(http);
        factory.setReadTimeout(props.timeout());
        return new GeminiProvider(props, apiKey, RestClient.builder().requestFactory(factory).build(),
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
        String url = props.baseUrl() + "/v1beta/models/" + props.model() + ":generateContent";
        AtomicInteger attempts = new AtomicInteger();
        JsonNode response = retry.run(() -> {
            attempts.incrementAndGet();
            limiter.acquire();
            return JsonPost.send(client, url, Map.of("x-goog-api-key", apiKey), body, GeminiProvider::retryDelay);
        });
        String model = props.provider() + "/" + response.path("modelVersion").asText(props.model());
        return new LlmResponse(model, toolInput(response, request.tool()), body, response, attempts.get());
    }

    /** Forced call of the one tool (mode ANY). No temperature: newer Gemini models ignore it and will reject it. */
    private ObjectNode body(LlmRequest request) {
        ObjectNode body = MAPPER.createObjectNode();
        body.putObject("systemInstruction").putArray("parts").addObject().put("text", request.system());
        ObjectNode user = body.putArray("contents").addObject().put("role", "user");
        user.putArray("parts").addObject().put("text", request.user());
        ObjectNode fn = body.putArray("tools").addObject().putArray("functionDeclarations").addObject();
        fn.put("name", request.tool().name());
        fn.put("description", request.tool().description());
        fn.set("parameters", GeminiSchema.toParameters(request.tool().inputSchema()));
        ObjectNode calling = body.putObject("toolConfig").putObject("functionCallingConfig").put("mode", "ANY");
        calling.putArray("allowedFunctionNames").add(request.tool().name());
        body.putObject("generationConfig").put("maxOutputTokens", props.maxTokens());
        return body;
    }

    private static JsonNode toolInput(JsonNode response, ToolSpec tool) {
        String blocked = response.path("promptFeedback").path("blockReason").asText("");
        if (!blocked.isEmpty()) {
            throw new LlmException("prompt blocked: " + blocked);
        }
        JsonNode candidate = response.path("candidates").path(0);
        String finish = candidate.path("finishReason").asText("");
        if (!finish.isEmpty() && !"STOP".equals(finish)) {
            throw new LlmException("model stopped with " + finish);
        }
        for (JsonNode part : candidate.path("content").path("parts")) {
            JsonNode call = part.path("functionCall");
            if (tool.name().equals(call.path("name").asText())) {
                return call.path("args");
            }
        }
        throw new LlmException("model did not call the tool");
    }

    /** Gemini states the wait in a google.rpc.RetryInfo detail, for example "retryDelay": "33s". */
    private static Duration retryDelay(String errorBody) {
        try {
            for (JsonNode detail : MAPPER.readTree(errorBody).path("error").path("details")) {
                Duration d = JsonPost.seconds(detail.path("retryDelay").asText(null));
                if (d != null) {
                    return d;
                }
            }
        } catch (Exception e) {
            return null;
        }
        return null;
    }
}
