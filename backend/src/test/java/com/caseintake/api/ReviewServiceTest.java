package com.caseintake.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.caseintake.catalog.Catalog;
import com.caseintake.catalog.CatalogLoader;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.IntNode;
import com.fasterxml.jackson.databind.node.TextNode;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.HttpStatus;

class ReviewServiceTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-28T09:00:00Z"), ZoneOffset.UTC);

    @TempDir
    Path root;

    private ReviewService service;
    private ReviewStore store;

    @BeforeEach
    void setUp() {
        ApiFixtures.write(root);
        PathsProperties paths = ApiFixtures.paths(root);
        Catalog catalog = CatalogLoader.load(root.resolve("catalog.json"));
        store = new ReviewStore(paths.reviewDir(), CLOCK);
        service = new ReviewService(catalog, new DocumentRepository(paths, catalog, store), store);
    }

    private static ApiException error(Runnable r) {
        try {
            r.run();
        } catch (ApiException e) {
            return e;
        }
        throw new AssertionError("expected ApiException");
    }

    @Test
    void acceptAndRejectAreStored() {
        JsonNode accepted = service.apply("A1", 0, "alpha_code", new ReviewRequest("accept", null));
        service.apply("A1", 1, "alpha_code", new ReviewRequest("reject", null));

        assertThat(accepted.get("action").asText()).isEqualTo("accept");
        assertThat(store.read("A1").at("/1/alpha_code/action").asText()).isEqualTo("reject");
    }

    @Test
    void editStoresTheReviewerValueAfterCatalogValidation() {
        JsonNode edited = service.apply("A1", 0, "alpha_code", new ReviewRequest("edit", TextNode.valueOf("a_one")));

        assertThat(edited.get("value").asText()).isEqualTo("a_one");
    }

    @Test
    void editFailingTheCatalogIsABadRequestWithTheReason() {
        ApiException e = error(() -> service.apply("A1", 0, "alpha_code",
                new ReviewRequest("edit", TextNode.valueOf("a_nine"))));

        assertThat(e.status()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(e.getMessage()).contains("not an option code: 'a_nine'");
        assertThat(store.read("A1")).isEmpty();
    }

    @Test
    void editWithoutAValueOrAnUnknownActionIsABadRequest() {
        assertThat(error(() -> service.apply("A1", 0, "alpha_code", new ReviewRequest("edit", null))).status())
                .isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(error(() -> service.apply("A1", 0, "alpha_code", new ReviewRequest("approve", null)))
                .getMessage()).contains("accept, reject, edit or clear");
        assertThat(error(() -> service.apply("A1", 0, "alpha_code", new ReviewRequest("accept", IntNode.valueOf(1))))
                .getMessage()).contains("Only an edit");
    }

    @Test
    void unknownDocumentCaseOrFieldIsNotFound() {
        assertThat(error(() -> service.apply("Z9", 0, "alpha_code", new ReviewRequest("accept", null))).status())
                .isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(error(() -> service.apply("A1", 5, "alpha_code", new ReviewRequest("accept", null))).getMessage())
                .isEqualTo("Document A1 has no case 5");
        assertThat(error(() -> service.apply("A1", 0, "not_a_field", new ReviewRequest("accept", null))).getMessage())
                .isEqualTo("No field not_a_field in the catalog");
    }

    @Test
    void clearRemovesTheDecision() {
        service.apply("A1", 0, "alpha_code", new ReviewRequest("accept", null));

        JsonNode cleared = service.apply("A1", 0, "alpha_code", new ReviewRequest("clear", null));

        assertThat(cleared.isNull()).isTrue();
        assertThat(store.read("A1")).isEmpty();
    }
}
