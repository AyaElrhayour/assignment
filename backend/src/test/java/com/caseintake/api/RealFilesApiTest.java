package com.caseintake.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

/** The default paths serve the committed out/ and documents/ of this repository. */
@SpringBootTest
@AutoConfigureMockMvc
class RealFilesApiTest {
    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Autowired
    MockMvc mvc;

    private JsonNode getJson(String url) throws Exception {
        return MAPPER.readTree(mvc.perform(get(url)).andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString(java.nio.charset.StandardCharsets.UTF_8));
    }

    @Test
    void everyCommittedOutputIsListedAndServedWithItsText() throws Exception {
        JsonNode list = getJson("/api/documents");
        try (Stream<Path> outs = Files.list(Path.of("../out"))) {
            assertThat(list.size()).isEqualTo((int) outs.filter(p -> p.toString().endsWith(".json"))
                    .filter(p -> !p.getFileName().toString().equals("duplicates.json")).count());
        }
        assertThat(list.size()).isPositive();
        for (JsonNode summary : list) {
            String id = summary.get("id").asText();
            JsonNode detail = getJson("/api/documents/" + id);
            assertThat(detail.get("extraction")).isEqualTo(MAPPER.readTree(Path.of("../out", id + ".json").toFile()));
            assertThat(summary.get("title").asText()).isNotBlank();
            try (Stream<Path> txt = Files.walk(Path.of("../documents"))) {
                Path source = txt.filter(p -> p.getFileName().toString().equals(id + ".txt")).findFirst()
                        .orElse(null);
                assertThat(detail.get("text").asText())
                        .isEqualTo(source == null ? "" : Files.readString(source));
            }
        }
    }

    @Test
    void catalogIsTheRepositoryCatalog() throws Exception {
        assertThat(getJson("/api/catalog")).isEqualTo(MAPPER.readTree(Path.of("../catalog/field_catalog.json")
                .toFile()));
    }
}
