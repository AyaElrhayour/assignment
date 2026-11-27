package com.caseintake.llm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.Path;
import java.time.Clock;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ReplayProviderTest {

    @TempDir
    Path root;

    @Test
    void returnsTheRecordingWhateverTheRequestSays() {
        FixtureStore store = new FixtureStore(root, Clock.systemUTC());
        store.save(FixtureStoreTest.request("D01", "extract"), FixtureStoreTest.response(), "pv1");
        LlmRequest different = new LlmRequest("D01", "extract", "a completely different system prompt",
                "other user text", new ToolSpec("record_extraction", "changed", new ObjectMapper().createObjectNode()));

        LlmResponse r = new ReplayProvider(store).complete(different);

        assertThat(r.toolInput()).isEqualTo(FixtureStoreTest.response().toolInput());
        assertThat(r.providerModel()).isEqualTo("anthropic/claude-x");
    }

    @Test
    void missingStageThrowsMissingRecording() {
        FixtureStore store = new FixtureStore(root, Clock.systemUTC());
        store.save(FixtureStoreTest.request("D01", "extract"), FixtureStoreTest.response(), "pv1");

        assertThatThrownBy(() -> new ReplayProvider(store).complete(FixtureStoreTest.request("D01", "verify")))
                .isInstanceOfSatisfying(MissingRecordingException.class, e -> {
                    assertThat(e.documentId()).isEqualTo("D01");
                    assertThat(e.stage()).isEqualTo("verify");
                    assertThat(e).isInstanceOf(LlmException.class).hasMessageContaining("D01")
                            .hasMessageContaining("verify");
                });
    }

    @Test
    void idSaysReplay() {
        assertThat(new ReplayProvider(new FixtureStore(root, Clock.systemUTC())).id()).isEqualTo("replay");
    }
}
