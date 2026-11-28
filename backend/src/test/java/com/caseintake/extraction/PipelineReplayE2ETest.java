package com.caseintake.extraction;

import static com.caseintake.extraction.E2eFiles.MAPPER;
import static com.caseintake.extraction.E2eFiles.read;
import static com.caseintake.extraction.E2eFiles.resource;
import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Iterator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PipelineReplayE2ETest {

    @TempDir
    Path tmp;

    private final ByteArrayOutputStream stdout = new ByteArrayOutputStream();

    private Path replay(Path catalog, Path docs, String outName) {
        Path out = tmp.resolve(outName);
        int code = PipelineCommand.run(new String[] {"--mode", "replay", "--docs", docs.toString(), "--catalog",
                catalog.toString(), "--out", out.toString(), "--fixtures", resource("fixtures").toString()},
                new PrintStream(stdout, true, StandardCharsets.UTF_8), System.err);
        assertThat(code).isZero();
        return out;
    }

    private Path replay(Path catalog) {
        return replay(catalog, E2eFiles.copyDocs(tmp.resolve("docs")), "out");
    }

    private static JsonNode fieldsOf(JsonNode doc) {
        return doc.at("/cases/0/fields");
    }

    @Test
    void replayReproducesTheExpectedOutput() {
        Path out = replay(resource("catalog.json"));

        assertThat(E2eFiles.fileNames(out)).containsExactly("T01.json", "T02.json", "duplicates.json");
        assertThat(read(out.resolve("T01.json"))).isEqualTo(read(resource("expected/T01.json")));
        assertThat(read(out.resolve("duplicates.json")).get("groups")).isEmpty();
    }

    @Test
    void replayIsByteForByteRepeatable() {
        Path docs = E2eFiles.copyDocs(tmp.resolve("docs"));
        Path first = replay(resource("catalog.json"), docs, "out1");
        Path second = replay(resource("catalog.json"), docs, "out2");

        for (String name : E2eFiles.fileNames(first)) {
            assertThat(E2eFiles.text(second.resolve(name))).isEqualTo(E2eFiles.text(first.resolve(name)));
        }
    }

    @Test
    void fieldAddedToTheCatalogIsUnknownInEveryCaseAndNothingElseChanges() {
        Path catalog = E2eFiles.catalogVariant(tmp.resolve("catalog.json"), c -> {
            ObjectNode f = ((ArrayNode) c.get("fields")).addObject();
            f.put("id", "extra_mark").put("label", "Extra mark").put("section", "s_item").put("type", "coded");
            f.putArray("options").addObject().put("code", "x_yes").put("label", "Yes");
        });

        Path out = replay(catalog);

        for (String name : E2eFiles.fileNames(out)) {
            if (name.equals("duplicates.json")) {
                continue;
            }
            for (JsonNode c : read(out.resolve(name)).get("cases")) {
                assertThat(c.at("/fields/extra_mark")).isEqualTo(MAPPER.createObjectNode().put("status", "unknown")
                        .put("note", E2eFiles.MISSING_NOTE));
            }
        }
        ObjectNode t01 = (ObjectNode) fieldsOf(read(out.resolve("T01.json"))).deepCopy();
        t01.remove("extra_mark");
        assertThat(t01).isEqualTo(fieldsOf(read(resource("expected/T01.json"))));
    }

    @Test
    void tightenedOptionListTurnsTheRecordedValueUnknownWithItsQuantity() {
        Path catalog = E2eFiles.catalogVariant(tmp.resolve("catalog.json"), c -> {
            for (JsonNode f : c.get("fields")) {
                if (f.get("id").asText().equals("item_unit")) {
                    Iterator<JsonNode> it = f.get("options").elements();
                    while (it.hasNext()) {
                        if (it.next().get("code").asText().equals("u_mg")) {
                            it.remove();
                        }
                    }
                }
            }
        });

        JsonNode fields = fieldsOf(read(replay(catalog).resolve("T01.json")));

        assertThat(fields.get("item_unit")).isEqualTo(MAPPER.createObjectNode().put("status", "unknown")
                .put("note", "Value \"u_mg\" failed catalog validation: not an option code: 'u_mg'."));
        assertThat(fields.get("item_qty")).isEqualTo(MAPPER.createObjectNode().put("status", "unknown")
                .put("note", "Cited the same text as Item unit, which was set to unknown."));
        assertThat(fields.get("item_name")).isEqualTo(fieldsOf(read(resource("expected/T01.json"))).get("item_name"));
    }

    @Test
    void valueQuotedOnlyFromInstructionsToAutomatedSystemsIsUnknown() {
        JsonNode t02 = read(replay(resource("catalog.json")).resolve("T02.json"));

        assertThat(t02.get("flags")).containsExactly(MAPPER.getNodeFactory().textNode("possible_prompt_injection"));
        assertThat(fieldsOf(t02).get("seen_on")).isEqualTo(MAPPER.createObjectNode().put("status", "unknown")
                .put("note", "Only supported by text that looks like an instruction to automated systems."));
        assertThat(fieldsOf(t02).at("/item_name/status").asText()).isEqualTo("extracted");
    }

    @Test
    void unsupportedDocumentIsWrittenAndUnrecordedDocumentIsSkipped() throws Exception {
        Path docs = E2eFiles.copyDocs(tmp.resolve("docs"));
        Files.writeString(docs.resolve("T03.pdf"), "%PDF-1.4");
        Files.writeString(docs.resolve("T04.txt"), "A report nobody recorded.");

        Path out = replay(resource("catalog.json"), docs, "out");

        assertThat(E2eFiles.fileNames(out)).containsExactly("T01.json", "T02.json", "T03.json", "duplicates.json");
        JsonNode t03 = read(out.resolve("T03.json"));
        assertThat(t03.get("flags")).containsExactly(MAPPER.getNodeFactory().textNode("unsupported_format"));
        assertThat(t03.get("cases")).isEmpty();
        assertThat(stdout.toString(StandardCharsets.UTF_8)).contains("T04  skipped: no recording");
    }

    @Test
    void twoReportsOfTheSameCaseAreListedAsDuplicates() throws Exception {
        Path docs = E2eFiles.copyDocs(tmp.resolve("docs"));
        Files.copy(resource("dup/T05.txt"), docs.resolve("T05.txt"));

        Path out = replay(resource("catalog.json"), docs, "out");

        JsonNode groups = read(out.resolve("duplicates.json")).get("groups");
        assertThat(groups).hasSize(1);
        assertThat(groups.get(0).get("document_ids").toString()).isEqualTo("[\"T01\",\"T05\"]");
        assertThat(groups.get(0).get("confidence").asText()).isEqualTo("high");
        assertThat(groups.get(0).get("reason").asText()).contains("follow-up");
        assertThat(stdout.toString(StandardCharsets.UTF_8)).contains("duplicates: T01+T05");
    }

    @Test
    void duplicatesOnlyLeavesTheDocumentOutputsAlone() throws Exception {
        Path docs = E2eFiles.copyDocs(tmp.resolve("docs"));
        Files.copy(resource("dup/T05.txt"), docs.resolve("T05.txt"));
        Path out = replay(resource("catalog.json"), docs, "out");
        Files.delete(out.resolve("duplicates.json"));
        long before = Files.getLastModifiedTime(out.resolve("T01.json")).toMillis();

        int code = PipelineCommand.run(new String[] {"--mode", "replay", "--duplicates-only", "--docs", docs.toString(),
                "--catalog", resource("catalog.json").toString(), "--out", out.toString(), "--fixtures",
                resource("fixtures").toString()}, new PrintStream(stdout, true, StandardCharsets.UTF_8), System.err);

        assertThat(code).isZero();
        assertThat(read(out.resolve("duplicates.json")).get("groups")).hasSize(1);
        assertThat(Files.getLastModifiedTime(out.resolve("T01.json")).toMillis()).isEqualTo(before);
    }

    @Test
    void onlyLimitsTheRun() {
        Path out = tmp.resolve("out");
        int code = PipelineCommand.run(new String[] {"--docs", E2eFiles.copyDocs(tmp.resolve("docs")).toString(),
                "--catalog", resource("catalog.json").toString(), "--out", out.toString(),
                "--fixtures", resource("fixtures").toString(), "--only", "T02"},
                new PrintStream(stdout, true, StandardCharsets.UTF_8), System.err);

        assertThat(code).isZero();
        assertThat(E2eFiles.fileNames(out)).containsExactly("T02.json", "duplicates.json");
    }
}
