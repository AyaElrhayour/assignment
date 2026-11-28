package com.caseintake.extraction;

import static com.caseintake.extraction.E2eFiles.read;
import static com.caseintake.extraction.E2eFiles.resource;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.caseintake.catalog.Catalog;
import com.caseintake.catalog.CatalogLoader;
import com.caseintake.llm.AnthropicProvider;
import com.caseintake.llm.FixtureStore;
import com.caseintake.llm.LlmProperties;
import com.caseintake.llm.ProviderFactory.Mode;
import com.caseintake.llm.RateLimiter;
import com.caseintake.llm.RecordingProvider;
import com.caseintake.llm.RetryPolicy;
import com.caseintake.llm.Sleeper;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.util.Random;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class PipelineLiveE2ETest {
    private static final String KEY = "test-key-value-not-secret";
    private static final String URL = "https://api.example.test/v1/messages";
    private static final LlmProperties PROPS = new LlmProperties("anthropic", "claude-sonnet-5-5",
            "https://api.example.test", 1000, 1000, 2, Duration.ofSeconds(5));

    @TempDir
    Path tmp;

    private final RestClient.Builder builder = RestClient.builder();
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    private final Catalog catalog = CatalogLoader.load(resource("catalog.json"));
    private final PrintStream quiet = new PrintStream(new ByteArrayOutputStream(), true, StandardCharsets.UTF_8);

    private void respondWithRecording(String doc, String stage) {
        server.expect(requestTo(URL)).andExpect(content().string(containsString("Field report " + doc)))
                .andRespond(withSuccess(read(resource("fixtures/" + doc + "/" + stage + ".json")).get("response")
                        .toString(), MediaType.APPLICATION_JSON));
    }

    private Path live(Path docs, Path fixtures) {
        Sleeper noWait = d -> { };
        AnthropicProvider api = new AnthropicProvider(PROPS, KEY, builder.build(),
                new RateLimiter(1000, Clock.systemUTC(), noWait),
                new RetryPolicy(PROPS.maxAttempts(), Duration.ofMillis(1), Duration.ofMillis(1), noWait,
                        new Random(1)));
        PromptBuilder prompts = new PromptBuilder(catalog, PromptTemplates.fromClasspath());
        Path out = tmp.resolve("live-out");
        int code = PipelineCommand.execute(new PipelineCommand.Options(Mode.LIVE, docs, resource("catalog.json"), out,
                fixtures, Set.of(), false), catalog, prompts, new RecordingProvider(api, new FixtureStore(fixtures),
                prompts.promptVersion()), PROPS.providerId(), quiet);
        assertThat(code).isZero();
        server.verify();
        return out;
    }

    private Path replay(Path docs, Path fixtures) {
        Path out = tmp.resolve("replay-out");
        assertThat(PipelineCommand.run(new String[] {"--mode", "replay", "--docs", docs.toString(), "--catalog",
                resource("catalog.json").toString(), "--out", out.toString(), "--fixtures", fixtures.toString()},
                quiet, System.err)).isZero();
        return out;
    }

    private static void assertSameFiles(Path a, Path b) {
        assertThat(E2eFiles.fileNames(b)).isEqualTo(E2eFiles.fileNames(a));
        for (String name : E2eFiles.fileNames(a)) {
            assertThat(E2eFiles.text(b.resolve(name))).as(name).isEqualTo(E2eFiles.text(a.resolve(name)));
        }
    }

    @Test
    void liveRunRecordsFixturesThatReplayToTheSameOutput() throws Exception {
        respondWithRecording("T01", "extract");
        respondWithRecording("T01", "verify");
        respondWithRecording("T02", "extract");
        respondWithRecording("T02", "verify");
        Path docs = E2eFiles.copyDocs(tmp.resolve("docs"));
        Path fixtures = tmp.resolve("fixtures");

        Path liveOut = live(docs, fixtures);

        assertThat(read(liveOut.resolve("T01.json"))).isEqualTo(read(resource("expected/T01.json")));
        assertSameFiles(liveOut, replay(docs, fixtures));
        try (Stream<Path> files = Files.walk(fixtures)) {
            for (Path f : files.filter(Files::isRegularFile).toList()) {
                assertThat(Files.readString(f)).doesNotContain(KEY).doesNotContainIgnoringCase("x-api-key");
            }
        }
    }

    @Test
    void failedLiveExtractionReplaysAsTheSameFailure() {
        server.expect(requestTo(URL)).andRespond(withStatus(HttpStatusCode.valueOf(400)).body("{\"error\":{}}"));
        server.expect(requestTo(URL)).andRespond(withStatus(HttpStatusCode.valueOf(400)).body("{\"error\":{}}"));
        respondWithRecording("T02", "extract");
        respondWithRecording("T02", "verify");
        Path docs = E2eFiles.copyDocs(tmp.resolve("docs"));
        Path fixtures = tmp.resolve("fixtures");

        Path liveOut = live(docs, fixtures);

        assertThat(read(liveOut.resolve("T01.json")).get("flags").toString()).isEqualTo("[\"extraction_failed\"]");
        assertSameFiles(liveOut, replay(docs, fixtures));
    }
}
