package com.caseintake.api;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.IntNode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ReviewStoreTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-28T09:00:00Z"), ZoneOffset.UTC);

    @TempDir
    Path dir;

    @Test
    void noReviewYetIsAnEmptyObject() {
        assertThat(new ReviewStore(dir.resolve("review"), CLOCK).read("D1")).isEmpty();
    }

    @Test
    void storesActionsPerCaseAndFieldWithTheTime() throws Exception {
        ReviewStore store = new ReviewStore(dir.resolve("review"), CLOCK);

        JsonNode accepted = store.set("D1", 0, "f_a", "accept", null);
        store.set("D1", 1, "f_b", "edit", IntNode.valueOf(45));

        assertThat(accepted.toString()).isEqualTo("{\"action\":\"accept\",\"at\":\"2026-11-28T09:00:00Z\"}");
        JsonNode all = store.read("D1");
        assertThat(all.at("/0/f_a/action").asText()).isEqualTo("accept");
        assertThat(all.at("/1/f_b/value").asInt()).isEqualTo(45);
        JsonNode file = new ObjectMapper().readTree(Files.readString(dir.resolve("review/D1.json")));
        assertThat(file).isEqualTo(all);
    }

    @Test
    void aLaterActionReplacesTheEarlierOne() {
        ReviewStore store = new ReviewStore(dir.resolve("review"), CLOCK);
        store.set("D1", 0, "f_a", "edit", IntNode.valueOf(1));

        store.set("D1", 0, "f_a", "reject", null);

        assertThat(store.read("D1").at("/0/f_a").has("value")).isFalse();
        assertThat(store.read("D1").at("/0/f_a/action").asText()).isEqualTo("reject");
    }

    @Test
    void clearRemovesTheEntryAndEmptyCases() {
        ReviewStore store = new ReviewStore(dir.resolve("review"), CLOCK);
        store.set("D1", 0, "f_a", "accept", null);
        store.set("D1", 0, "f_b", "accept", null);

        store.clear("D1", 0, "f_a");
        assertThat(store.read("D1").at("/0").has("f_a")).isFalse();
        store.clear("D1", 0, "f_b");
        assertThat(store.read("D1")).isEmpty();
        store.clear("D9", 3, "f_x");
        assertThat(store.read("D9")).isEmpty();
    }
}
