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
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.client.ResponseActions;
import org.springframework.web.client.RestClient;

class AnthropicProviderTest {
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String KEY = "test-key-value-not-secret";
    private static final String URL = "https://api.example.test/v1/messages";
    private static final LlmProperties PROPS = new LlmProperties("anthropic", "claude-test", "https://api.example.test",
            1234, 1000, 3, Duration.ofSeconds(5));

    private final RecordingSleeper sleeper = new RecordingSleeper();
    private MockRestServiceServer server;
    private AnthropicProvider provider;

    private static LlmRequest request() {
        ObjectNode schema = MAPPER.createObjectNode().put("type", "object");
        return new LlmRequest("D1", "extract", "system text", "user text",
                new ToolSpec("record_extraction", "Record it.", schema));
    }

    private static String toolResponse(String stopReason) {
        return """
                {"id":"msg_1","model":"claude-test-2026","stop_reason":"%s","content":[
                  {"type":"thinking","thinking":""},
                  {"type":"text","text":"Recording."},
                  {"type":"tool_use","id":"tu_1","name":"record_extraction","input":{"cases":[]}}]}"""
                .formatted(stopReason);
    }

    private ResponseActions expectCall() {
        return server.expect(requestTo(URL)).andExpect(method(HttpMethod.POST));
    }

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        provider = new AnthropicProvider(PROPS, KEY, builder.build(), new RateLimiter(1000, sleeper, sleeper),
                new RetryPolicy(PROPS.maxAttempts(), Duration.ofMillis(100), Duration.ofSeconds(2), sleeper,
                        new Random(3)));
    }

    @Test
    void sendsTheRequestBodyAndHeaders() throws Exception {
        expectCall()
                .andExpect(header("x-api-key", KEY))
                .andExpect(header("anthropic-version", "2023-06-01"))
                .andExpect(header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE))
                .andRespond(withSuccess(toolResponse("tool_use"), MediaType.APPLICATION_JSON));

        LlmResponse r = provider.complete(request());

        JsonNode body = r.rawRequest();
        assertThat(body.get("model").asText()).isEqualTo("claude-test");
        assertThat(body.get("max_tokens").asInt()).isEqualTo(1234);
        assertThat(body.get("system").asText()).isEqualTo("system text");
        assertThat(body.get("messages")).hasSize(1);
        assertThat(body.at("/messages/0/role").asText()).isEqualTo("user");
        assertThat(body.at("/messages/0/content").asText()).isEqualTo("user text");
        assertThat(body.at("/tools/0/name").asText()).isEqualTo("record_extraction");
        assertThat(body.at("/tools/0/description").asText()).isEqualTo("Record it.");
        assertThat(body.at("/tools/0/input_schema/type").asText()).isEqualTo("object");
        assertThat(body.at("/tool_choice/type").asText()).isEqualTo("auto");
        assertThat(body.at("/tool_choice/disable_parallel_tool_use").asBoolean()).isTrue();
        assertThat(body.has("temperature")).isFalse();
        server.verify();
    }

    @Test
    void returnsTheToolInputAndProviderModel() {
        expectCall().andRespond(withSuccess(toolResponse("tool_use"), MediaType.APPLICATION_JSON));

        LlmResponse r = provider.complete(request());

        assertThat(r.toolInput().has("cases")).isTrue();
        assertThat(r.providerModel()).isEqualTo("anthropic/claude-test-2026");
        assertThat(r.rawResponse().get("id").asText()).isEqualTo("msg_1");
        assertThat(r.attempts()).isEqualTo(1);
    }

    @Test
    void recordedRequestAndResponseNeverContainTheKey() {
        expectCall().andRespond(withSuccess(toolResponse("tool_use"), MediaType.APPLICATION_JSON));

        LlmResponse r = provider.complete(request());

        assertThat(r.rawRequest().toString()).doesNotContain(KEY).doesNotContain("x-api-key");
        assertThat(r.rawResponse().toString()).doesNotContain(KEY);
    }

    @Test
    void rateLimitIsRetriedAfterTheRetryAfterDelay() {
        expectCall().andRespond(withStatus(HttpStatusCode.valueOf(429)).header("retry-after", "3")
                .body("{\"type\":\"error\"}"));
        expectCall().andRespond(withSuccess(toolResponse("tool_use"), MediaType.APPLICATION_JSON));

        LlmResponse r = provider.complete(request());

        assertThat(r.attempts()).isEqualTo(2);
        assertThat(sleeper.sleeps).hasSize(1);
        assertThat(sleeper.sleeps.get(0)).isGreaterThanOrEqualTo(Duration.ofSeconds(3));
        server.verify();
    }

    @Test
    void overloadedAndServerErrorsAreRetried() {
        expectCall().andRespond(withStatus(HttpStatusCode.valueOf(529)));
        expectCall().andRespond(withStatus(HttpStatusCode.valueOf(503)));
        expectCall().andRespond(withSuccess(toolResponse("tool_use"), MediaType.APPLICATION_JSON));

        assertThat(provider.complete(request()).attempts()).isEqualTo(3);
        server.verify();
    }

    @Test
    void timeoutIsRetried() {
        expectCall().andRespond(withException(new SocketTimeoutException("read timed out")));
        expectCall().andRespond(withSuccess(toolResponse("tool_use"), MediaType.APPLICATION_JSON));

        assertThat(provider.complete(request()).attempts()).isEqualTo(2);
    }

    @Test
    void clientErrorFailsWithoutRetry() {
        expectCall().andRespond(withStatus(HttpStatusCode.valueOf(400))
                .body("{\"error\":{\"message\":\"bad tool_choice\"}}"));

        assertThatThrownBy(() -> provider.complete(request())).isInstanceOf(LlmException.class)
                .hasMessageContaining("400").hasMessageContaining("bad tool_choice")
                .satisfies(e -> assertThat(e.getMessage()).doesNotContain(KEY));
        server.verify();
    }

    @Test
    void givesUpAfterMaxAttemptsOfRateLimits() {
        server.expect(times(3), requestTo(URL)).andRespond(withStatus(HttpStatusCode.valueOf(429)));

        assertThatThrownBy(() -> provider.complete(request())).isInstanceOf(LlmException.class)
                .hasMessageContaining("3 attempts");
        server.verify();
    }

    @Test
    void responseWithoutAToolCallFails() {
        expectCall().andRespond(withSuccess(
                "{\"model\":\"m\",\"stop_reason\":\"end_turn\",\"content\":[{\"type\":\"text\",\"text\":\"hi\"}]}",
                MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> provider.complete(request())).isInstanceOf(LlmException.class)
                .hasMessage("model did not call the tool");
    }

    @Test
    void callOfAnotherToolDoesNotCount() {
        expectCall().andRespond(withSuccess(toolResponse("tool_use").replace("record_extraction", "other_tool"),
                MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> provider.complete(request())).hasMessage("model did not call the tool");
    }

    @Test
    void truncatedOutputFails() {
        expectCall().andRespond(withSuccess(toolResponse("max_tokens"), MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> provider.complete(request())).isInstanceOf(LlmException.class)
                .hasMessageContaining("max_tokens");
    }

    @Test
    void refusalFails() {
        expectCall().andRespond(withSuccess(
                "{\"model\":\"m\",\"stop_reason\":\"refusal\",\"content\":[]}", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> provider.complete(request())).isInstanceOf(LlmException.class)
                .hasMessageContaining("refus");
    }

    @Test
    void idNamesProviderAndModel() {
        assertThat(provider.id()).isEqualTo("anthropic/claude-test");
    }

    @Test
    void missingKeyFailsFastNamingTheVariable() {
        assertThatThrownBy(() -> new AnthropicProvider(PROPS, null, RestClient.create(), null, null))
                .isInstanceOf(LlmException.class).hasMessageContaining("ANTHROPIC_API_KEY");
        assertThatThrownBy(() -> new AnthropicProvider(PROPS, "  ", RestClient.create(), null, null))
                .isInstanceOf(LlmException.class).hasMessageContaining("ANTHROPIC_API_KEY");
    }
}
