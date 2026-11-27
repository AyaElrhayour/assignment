package com.caseintake.llm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.ExpectedCount.times;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.net.SocketTimeoutException;
import java.time.Duration;
import java.util.Random;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.client.ResponseActions;
import org.springframework.web.client.RestClient;

class GeminiProviderTest {
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String KEY = "test-gemini-key-not-secret";
    private static final String URL = "https://gl.example.test/v1beta/models/gemini-test:generateContent";
    private static final LlmProperties PROPS = new LlmProperties("gemini", "gemini-test", "https://gl.example.test",
            1234, 1000, 3, Duration.ofSeconds(5));

    private final RecordingSleeper sleeper = new RecordingSleeper();
    private MockRestServiceServer server;
    private GeminiProvider provider;

    private static LlmRequest request() throws Exception {
        ObjectNode schema = (ObjectNode) MAPPER.readTree(
                "{\"type\":\"object\",\"additionalProperties\":false,\"properties\":{\"cases\":{\"type\":\"array\"}}}");
        return new LlmRequest("D1", "extract", "system text", "user text",
                new ToolSpec("record_extraction", "Record it.", schema));
    }

    private static String callResponse(String finishReason, String name) {
        return """
                {"modelVersion":"gemini-test-001","responseId":"r1","candidates":[{"finishReason":"%s",
                  "content":{"role":"model","parts":[{"text":"Recording."},
                    {"functionCall":{"name":"%s","args":{"cases":[]}}}]}}]}""".formatted(finishReason, name);
    }

    private ResponseActions expectCall() {
        return server.expect(requestTo(URL)).andExpect(method(HttpMethod.POST));
    }

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        provider = new GeminiProvider(PROPS, KEY, builder.build(), new RateLimiter(1000, sleeper, sleeper),
                new RetryPolicy(PROPS.maxAttempts(), Duration.ofMillis(100), Duration.ofSeconds(2), sleeper,
                        new Random(3)));
    }

    @Test
    void sendsAForcedFunctionCallWithTheKeyInAHeader() throws Exception {
        expectCall().andExpect(header("x-goog-api-key", KEY))
                .andRespond(withSuccess(callResponse("STOP", "record_extraction"), MediaType.APPLICATION_JSON));

        LlmResponse r = provider.complete(request());

        JsonNode body = r.rawRequest();
        assertThat(body.at("/systemInstruction/parts/0/text").asText()).isEqualTo("system text");
        assertThat(body.at("/contents/0/role").asText()).isEqualTo("user");
        assertThat(body.at("/contents/0/parts/0/text").asText()).isEqualTo("user text");
        assertThat(body.at("/tools/0/functionDeclarations/0/name").asText()).isEqualTo("record_extraction");
        assertThat(body.at("/tools/0/functionDeclarations/0/description").asText()).isEqualTo("Record it.");
        assertThat(body.at("/tools/0/functionDeclarations/0/parameters/type").asText()).isEqualTo("OBJECT");
        assertThat(body.at("/tools/0/functionDeclarations/0/parameters").has("additionalProperties")).isFalse();
        assertThat(body.at("/toolConfig/functionCallingConfig/mode").asText()).isEqualTo("ANY");
        assertThat(body.at("/toolConfig/functionCallingConfig/allowedFunctionNames/0").asText())
                .isEqualTo("record_extraction");
        assertThat(body.at("/generationConfig/maxOutputTokens").asInt()).isEqualTo(1234);
        assertThat(body.at("/generationConfig").has("temperature")).isFalse();
        server.verify();
    }

    @Test
    void returnsTheArgumentsAndTheProviderQualifiedModel() throws Exception {
        expectCall().andRespond(withSuccess(callResponse("STOP", "record_extraction"), MediaType.APPLICATION_JSON));

        LlmResponse r = provider.complete(request());

        assertThat(r.toolInput().has("cases")).isTrue();
        assertThat(r.providerModel()).isEqualTo("gemini/gemini-test-001");
        assertThat(r.attempts()).isEqualTo(1);
        assertThat(r.rawRequest().toString()).doesNotContain(KEY);
        assertThat(r.rawResponse().toString()).doesNotContain(KEY);
    }

    @Test
    void rateLimitHonoursTheRetryDelayInTheErrorBody() throws Exception {
        expectCall().andRespond(withStatus(HttpStatusCode.valueOf(429)).contentType(MediaType.APPLICATION_JSON)
                .body("""
                        {"error":{"code":429,"status":"RESOURCE_EXHAUSTED","message":"quota","details":[
                          {"@type":"type.googleapis.com/google.rpc.RetryInfo","retryDelay":"7s"}]}}"""));
        expectCall().andRespond(withSuccess(callResponse("STOP", "record_extraction"), MediaType.APPLICATION_JSON));

        LlmResponse r = provider.complete(request());

        assertThat(r.attempts()).isEqualTo(2);
        assertThat(sleeper.sleeps).hasSize(1);
        assertThat(sleeper.sleeps.get(0)).isGreaterThanOrEqualTo(Duration.ofSeconds(7));
    }

    @Test
    void rateLimitHonoursARetryAfterHeader() throws Exception {
        expectCall().andRespond(withStatus(HttpStatusCode.valueOf(429)).header("retry-after", "4"));
        expectCall().andRespond(withSuccess(callResponse("STOP", "record_extraction"), MediaType.APPLICATION_JSON));

        provider.complete(request());

        assertThat(sleeper.sleeps.get(0)).isGreaterThanOrEqualTo(Duration.ofSeconds(4));
    }

    @Test
    void unavailableAndTimeoutsAreRetried() throws Exception {
        expectCall().andRespond(withStatus(HttpStatusCode.valueOf(503)));
        expectCall().andRespond(withException(new SocketTimeoutException("read timed out")));
        expectCall().andRespond(withSuccess(callResponse("STOP", "record_extraction"), MediaType.APPLICATION_JSON));

        assertThat(provider.complete(request()).attempts()).isEqualTo(3);
    }

    @Test
    void badRequestFailsWithoutRetry() {
        expectCall().andRespond(withStatus(HttpStatusCode.valueOf(400))
                .body("{\"error\":{\"code\":400,\"message\":\"Invalid JSON payload\"}}"));

        assertThatThrownBy(() -> provider.complete(request())).isInstanceOf(LlmException.class)
                .hasMessageContaining("400").hasMessageContaining("Invalid JSON payload")
                .satisfies(e -> assertThat(e.getMessage()).doesNotContain(KEY));
        server.verify();
    }

    @Test
    void givesUpAfterMaxAttempts() {
        server.expect(times(3), requestTo(URL)).andRespond(withStatus(HttpStatusCode.valueOf(429)));

        assertThatThrownBy(() -> provider.complete(request())).hasMessageContaining("3 attempts");
    }

    @Test
    void responseWithoutTheFunctionCallFails() {
        expectCall().andRespond(withSuccess(callResponse("STOP", "other_tool"), MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> provider.complete(request())).hasMessage("model did not call the tool");
    }

    @Test
    void truncatedMalformedOrBlockedOutputFails() {
        expectCall().andRespond(withSuccess(callResponse("MAX_TOKENS", "record_extraction"),
                MediaType.APPLICATION_JSON));
        assertThatThrownBy(() -> provider.complete(request())).hasMessageContaining("MAX_TOKENS");

        server.reset();
        expectCall().andRespond(withSuccess(callResponse("MALFORMED_FUNCTION_CALL", "record_extraction"),
                MediaType.APPLICATION_JSON));
        assertThatThrownBy(() -> provider.complete(request())).hasMessageContaining("MALFORMED_FUNCTION_CALL");

        server.reset();
        expectCall().andRespond(withSuccess("{\"promptFeedback\":{\"blockReason\":\"SAFETY\"}}",
                MediaType.APPLICATION_JSON));
        assertThatThrownBy(() -> provider.complete(request())).hasMessageContaining("SAFETY");
    }

    @Test
    void idNamesProviderAndModel() {
        assertThat(provider.id()).isEqualTo("gemini/gemini-test");
    }

    @Test
    void missingKeyFailsFastNamingTheVariable() {
        assertThatThrownBy(() -> new GeminiProvider(PROPS, " ", RestClient.create(), null, null))
                .isInstanceOf(LlmException.class).hasMessageContaining("GEMINI_API_KEY");
    }
}
