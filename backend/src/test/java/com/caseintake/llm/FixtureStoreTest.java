package com.caseintake.llm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FixtureStoreTest {
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-27T10:00:00Z"), ZoneOffset.UTC);

    @TempDir
    Path root;

    static JsonNode json(String s) {
        try {
            return MAPPER.readTree(s.replace('\'', '"'));
        } catch (Exception e) {
            throw new IllegalArgumentException(e);
        }
    }

    static LlmRequest request(String docId, String stage) {
        return new LlmRequest(docId, stage, "sys", "user", new ToolSpec("record_extraction", "d",
                MAPPER.createObjectNode()));
    }

    static LlmResponse response() {
        return new LlmResponse("anthropic/claude-x", json("{'cases':[{'label':'P'}]}"),
                json("{'model':'claude-x','system':'sys'}"), json("{'id':'msg_1','content':[]}"), 2);
    }

    @Test
    void saveThenLoadReturnsTheRecording() {
        FixtureStore store = new FixtureStore(root, CLOCK);

        store.save(request("D01", "extract"), response(), "abc123");
        LlmResponse loaded = store.load("D01", "extract").orElseThrow();

        assertThat(loaded.providerModel()).isEqualTo("anthropic/claude-x");
        assertThat(loaded.toolInput()).isEqualTo(response().toolInput());
        assertThat(loaded.rawRequest()).isEqualTo(response().rawRequest());
        assertThat(loaded.rawResponse()).isEqualTo(response().rawResponse());
        assertThat(loaded.attempts()).isEqualTo(2);
    }

    @Test
    void fileHasTheDocumentedLayoutAndKeyOrder() throws Exception {
        new FixtureStore(root, CLOCK).save(request("D01", "verify"), response(), "abc123");

        Path file = root.resolve("D01").resolve("verify.json");
        JsonNode saved = MAPPER.readTree(file.toFile());
        List<String> keys = new ArrayList<>();
        saved.fieldNames().forEachRemaining(keys::add);
        assertThat(keys).containsExactly("provider_model", "prompt_version", "recorded_at", "attempts", "request",
                "response", "tool_input");
        assertThat(saved.get("prompt_version").asText()).isEqualTo("abc123");
        assertThat(saved.get("recorded_at").asText()).isEqualTo("2026-11-27T10:00:00Z");
        assertThat(Files.readString(file)).endsWith("}\n").doesNotContain("\r");
    }

    @Test
    void savingTwiceGivesTheSameBytes() throws Exception {
        FixtureStore store = new FixtureStore(root, CLOCK);
        store.save(request("D01", "extract"), response(), "v1");
        byte[] first = Files.readAllBytes(root.resolve("D01/extract.json"));

        store.save(request("D01", "extract"), response(), "v1");

        assertThat(Files.readAllBytes(root.resolve("D01/extract.json"))).isEqualTo(first);
    }

    @Test
    void credentialFieldsAreRemovedAtAnyDepth() throws Exception {
        ObjectNode req = (ObjectNode) json("{'model':'m','x-api-key':'k1','headers':{'Authorization':'Bearer k2',"
                + "'x-trace':'t','x-goog-api-key':'k5'},'items':[{'api_key':'k3'}]}");
        LlmResponse resp = new LlmResponse("anthropic/m", json("{}"), req, json("{'X-Api-Key':'k4'}"), 1);

        new FixtureStore(root, CLOCK).save(request("D02", "extract"), resp, "v");

        String text = Files.readString(root.resolve("D02/extract.json"));
        assertThat(text).doesNotContainIgnoringCase("x-api-key").doesNotContainIgnoringCase("authorization")
                .doesNotContain("api_key").doesNotContain("k1").doesNotContain("k2").doesNotContain("k3")
                .doesNotContain("k4").doesNotContain("k5").contains("x-trace");
    }

    @Test
    void recordedFailureLoadsAsAnLlmException() throws Exception {
        FixtureStore store = new FixtureStore(root, CLOCK);
        store.saveFailure(request("D04", "verify"), "anthropic/claude-x", "HTTP 400: bad", "pv");

        JsonNode saved = MAPPER.readTree(root.resolve("D04/verify.json").toFile());
        List<String> keys = new ArrayList<>();
        saved.fieldNames().forEachRemaining(keys::add);
        assertThat(keys).containsExactly("provider_model", "prompt_version", "recorded_at", "error");
        assertThatThrownBy(() -> store.load("D04", "verify")).isInstanceOfSatisfying(RecordedFailureException.class,
                e -> assertThat(e.providerModel()).isEqualTo("anthropic/claude-x"))
                .hasMessage("recorded failure: HTTP 400: bad");
    }

    @Test
    void missingRecordingIsEmpty() {
        assertThat(new FixtureStore(root, CLOCK).load("D09", "extract")).isEmpty();
    }

    @Test
    void unreadableRecordingIsAnLlmException() throws Exception {
        Files.createDirectories(root.resolve("D03"));
        Files.writeString(root.resolve("D03/extract.json"), "{not json");

        assertThatThrownBy(() -> new FixtureStore(root, CLOCK).load("D03", "extract"))
                .isInstanceOf(LlmException.class).hasMessageContaining("D03");
    }

    @Test
    void idsThatCouldLeaveTheFixtureDirectoryAreRejected() {
        FixtureStore store = new FixtureStore(root, CLOCK);

        assertThatThrownBy(() -> store.load("../etc", "extract")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> store.save(request("D01", "a/b"), response(), "v"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> store.load("..", "extract")).isInstanceOf(IllegalArgumentException.class);
    }
}
