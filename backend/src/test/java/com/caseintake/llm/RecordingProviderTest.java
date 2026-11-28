package com.caseintake.llm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class RecordingProviderTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-27T10:00:00Z"), ZoneOffset.UTC);

    @TempDir
    Path root;

    @Test
    void recordsEverySuccessfulCallAndPassesItThrough() {
        FixtureStore store = new FixtureStore(root, CLOCK);
        LlmProvider delegate = new LlmProvider() {
            @Override
            public LlmResponse complete(LlmRequest r) {
                return FixtureStoreTest.response();
            }

            @Override
            public String id() {
                return "anthropic/claude-x";
            }
        };
        RecordingProvider recording = new RecordingProvider(delegate, store, "pv1");

        LlmResponse r = recording.complete(FixtureStoreTest.request("D01", "extract"));

        assertThat(r).isEqualTo(FixtureStoreTest.response());
        assertThat(recording.id()).isEqualTo("anthropic/claude-x");
        assertThat(store.load("D01", "extract")).isPresent();
    }

    @Test
    void failedCallIsRecordedSoReplayFailsTheSameWay() {
        AtomicInteger calls = new AtomicInteger();
        LlmProvider failing = new LlmProvider() {
            @Override
            public LlmResponse complete(LlmRequest r) {
                calls.incrementAndGet();
                throw new LlmException("model did not call the tool");
            }

            @Override
            public String id() {
                return "anthropic/m";
            }
        };
        FixtureStore store = new FixtureStore(root, CLOCK);
        RecordingProvider recording = new RecordingProvider(failing, store, "pv1");

        assertThatThrownBy(() -> recording.complete(FixtureStoreTest.request("D01", "extract")))
                .isInstanceOf(LlmException.class).hasMessage("model did not call the tool");
        assertThat(calls).hasValue(1);
        assertThatThrownBy(() -> new ReplayProvider(store).complete(FixtureStoreTest.request("D01", "extract")))
                .isInstanceOf(LlmException.class).isNotInstanceOf(MissingRecordingException.class)
                .hasMessageContaining("model did not call the tool");
    }

    @Test
    void everyExchangeOfOneRunIsKeptWhileReplayUsesTheLast() throws Exception {
        FixtureStore store = new FixtureStore(root, CLOCK);
        store.save(FixtureStoreTest.request("D01", "extract"), FixtureStoreTest.response(), "old-run");
        AtomicInteger calls = new AtomicInteger();
        LlmProvider flaky = new LlmProvider() {
            @Override
            public LlmResponse complete(LlmRequest r) {
                if (calls.incrementAndGet() == 1) {
                    throw new LlmException("model did not call the tool");
                }
                return FixtureStoreTest.response();
            }

            @Override
            public String id() {
                return "anthropic/m";
            }
        };
        RecordingProvider recording = new RecordingProvider(flaky, store, "pv1");

        assertThatThrownBy(() -> recording.complete(FixtureStoreTest.request("D01", "extract")));
        recording.complete(FixtureStoreTest.request("D01", "extract"));

        com.fasterxml.jackson.databind.JsonNode saved = new com.fasterxml.jackson.databind.ObjectMapper()
                .readTree(root.resolve("D01/extract.json").toFile());
        assertThat(saved.get("earlier_attempts")).hasSize(1);
        assertThat(saved.at("/earlier_attempts/0/error").asText()).isEqualTo("model did not call the tool");
        assertThat(saved.at("/earlier_attempts/0/prompt_version").asText()).isEqualTo("pv1");
        assertThat(store.load("D01", "extract").orElseThrow().toolInput()).isEqualTo(
                FixtureStoreTest.response().toolInput());
    }

    @Test
    void theFirstRecordingOfARunStartsClean() throws Exception {
        FixtureStore store = new FixtureStore(root, CLOCK);
        store.save(FixtureStoreTest.request("D01", "extract"), FixtureStoreTest.response(), "old-run");

        new RecordingProvider(new LlmProvider() {
            @Override
            public LlmResponse complete(LlmRequest r) {
                return FixtureStoreTest.response();
            }

            @Override
            public String id() {
                return "anthropic/m";
            }
        }, store, "pv1").complete(FixtureStoreTest.request("D01", "extract"));

        assertThat(new com.fasterxml.jackson.databind.ObjectMapper().readTree(root.resolve("D01/extract.json")
                .toFile()).has("earlier_attempts")).isFalse();
    }

    @Test
    void laterSuccessReplacesARecordedFailure() {
        FixtureStore store = new FixtureStore(root, CLOCK);
        store.saveFailure(FixtureStoreTest.request("D01", "extract"), "anthropic/m", "boom", "pv1");

        store.save(FixtureStoreTest.request("D01", "extract"), FixtureStoreTest.response(), "pv1");

        assertThat(store.load("D01", "extract")).isPresent();
    }

    @Test
    void liveExchangeRecordedThroughTheAnthropicProviderHoldsNoKey() throws Exception {
        String key = "test-key-value-not-secret";
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("https://api.example.test/v1/messages")).andRespond(withSuccess("""
                {"id":"msg_1","model":"claude-x","stop_reason":"tool_use","content":[
                  {"type":"tool_use","id":"t","name":"record_extraction","input":{"cases":[]}}]}""",
                MediaType.APPLICATION_JSON));
        RecordingSleeper sleeper = new RecordingSleeper();
        LlmProperties props = new LlmProperties("anthropic", "claude-x", "https://api.example.test", 100, 100, 2,
                Duration.ofSeconds(5));
        AnthropicProvider live = new AnthropicProvider(props, key, builder.build(),
                new RateLimiter(100, sleeper, sleeper),
                new RetryPolicy(2, Duration.ofMillis(1), Duration.ofMillis(2), sleeper, new Random(1)));

        new RecordingProvider(live, new FixtureStore(root, CLOCK), "pv1")
                .complete(FixtureStoreTest.request("D01", "extract"));

        String saved = Files.readString(root.resolve("D01/extract.json"));
        assertThat(saved).doesNotContain(key).doesNotContainIgnoringCase("x-api-key")
                .doesNotContainIgnoringCase("authorization").contains("\"provider_model\" : \"anthropic/claude-x\"");
    }
}
