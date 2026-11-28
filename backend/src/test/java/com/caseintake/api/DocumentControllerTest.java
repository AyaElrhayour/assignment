package com.caseintake.api;

import static org.hamcrest.Matchers.contains;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.util.FileSystemUtils;

@SpringBootTest
@AutoConfigureMockMvc
class DocumentControllerTest {
    private static final Path ROOT = createRoot();

    @Autowired
    MockMvc mvc;

    private static Path createRoot() {
        try {
            Path root = Files.createTempDirectory("api-test");
            ApiFixtures.write(root);
            return root;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    @DynamicPropertySource
    static void paths(DynamicPropertyRegistry r) {
        r.add("caseintake.paths.catalog", () -> ROOT.resolve("catalog.json").toString());
        r.add("caseintake.paths.documents", () -> ROOT.resolve("documents").toString());
        r.add("caseintake.paths.out", () -> ROOT.resolve("out").toString());
        r.add("caseintake.paths.review", () -> ROOT.resolve("review").toString());
    }

    @AfterAll
    static void cleanUp() throws IOException {
        FileSystemUtils.deleteRecursively(ROOT);
    }

    @Test
    void catalogIsServedAsLoaded() throws Exception {
        mvc.perform(get("/api/catalog")).andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(content().json(ApiFixtures.CATALOG, true));
    }

    @Test
    void documentsAreListedWithCamelCaseSummaries() throws Exception {
        mvc.perform(get("/api/documents")).andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", contains("A1", "B2")))
                .andExpect(jsonPath("$[0].title").value("Rash after a tablet 😀"))
                .andExpect(jsonPath("$[0].caseCount").value(2))
                .andExpect(jsonPath("$[0].flags", contains("multiple_patients")))
                .andExpect(jsonPath("$[1].caseCount").value(0));
    }

    @Test
    void documentDetailCarriesTextAndExtractionAsIs() throws Exception {
        mvc.perform(get("/api/documents/A1")).andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("A1"))
                .andExpect(jsonPath("$.title").value("Rash after a tablet 😀"))
                .andExpect(jsonPath("$.text").value(ApiFixtures.A1_TEXT))
                .andExpect(jsonPath("$.extraction.document_id").value("A1"))
                .andExpect(jsonPath("$.extraction.cases[1].case_index").value(1));
    }

    @Test
    void reviewActionsRoundTripWithoutTouchingTheOutput() throws Exception {
        byte[] before = Files.readAllBytes(ROOT.resolve("out/A1.json"));

        mvc.perform(patch("/api/documents/A1/cases/1/fields/alpha_code").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\":\"edit\",\"value\":\"a_one\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.action").value("edit"))
                .andExpect(jsonPath("$.value").value("a_one"))
                .andExpect(jsonPath("$.at").isString());

        mvc.perform(get("/api/documents/A1")).andExpect(jsonPath("$.review.1.alpha_code.value").value("a_one"));
        mvc.perform(get("/api/documents")).andExpect(jsonPath("$[0].progress.reviewed").value(1))
                .andExpect(jsonPath("$[0].progress.total").value(2));
        assertThat(Files.readAllBytes(ROOT.resolve("out/A1.json"))).isEqualTo(before);

        mvc.perform(patch("/api/documents/A1/cases/1/fields/alpha_code").contentType(MediaType.APPLICATION_JSON)
                .content("{\"action\":\"clear\"}")).andExpect(status().isNoContent());
        mvc.perform(get("/api/documents/A1")).andExpect(jsonPath("$.review").isEmpty());
    }

    @Test
    void invalidReviewRequestsAreRejectedWithTheirReason() throws Exception {
        mvc.perform(patch("/api/documents/A1/cases/0/fields/alpha_code").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\":\"edit\",\"value\":\"a_nine\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("bad_request"))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("a_nine")));
        mvc.perform(patch("/api/documents/A1/cases/0/fields/no_such").contentType(MediaType.APPLICATION_JSON)
                .content("{\"action\":\"accept\"}")).andExpect(status().isNotFound());
        mvc.perform(patch("/api/documents/A1.json/cases/0/fields/alpha_code").contentType(MediaType.APPLICATION_JSON)
                .content("{\"action\":\"accept\"}")).andExpect(status().isBadRequest());
        mvc.perform(patch("/api/documents/A1/cases/0/fields/alpha_code").contentType(MediaType.APPLICATION_JSON)
                .content("not json")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("bad_request"));
    }

    @Test
    void duplicatesAreServedOrEmpty() throws Exception {
        mvc.perform(get("/api/duplicates")).andExpect(status().isOk()).andExpect(jsonPath("$.groups").isEmpty());

        Files.writeString(ROOT.resolve("out/duplicates.json"),
                "{\"groups\":[{\"document_ids\":[\"A1\",\"B2\"],\"confidence\":\"high\",\"reason\":\"r\"}]}");
        try {
            mvc.perform(get("/api/duplicates")).andExpect(status().isOk())
                    .andExpect(jsonPath("$.groups[0].document_ids[1]").value("B2"));
        } finally {
            Files.delete(ROOT.resolve("out/duplicates.json"));
        }
    }

    @Test
    void unknownDocumentIsA404WithAJsonError() throws Exception {
        mvc.perform(get("/api/documents/Z9")).andExpect(status().isNotFound())
                .andExpect(content().json("{\"error\":\"not_found\",\"message\":\"No document Z9\"}", true));
    }

    @Test
    void idWithPathCharactersIsA400() throws Exception {
        mvc.perform(get("/api/documents/A1.json")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("bad_request"));
        mvc.perform(get("/api/documents/..%2Fcatalog")).andExpect(status().isBadRequest());
    }
}
