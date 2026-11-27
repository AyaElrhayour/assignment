package com.caseintake.output;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.DoubleNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class OutputWriterTest {
    private static final JsonNodeFactory F = JsonNodeFactory.instance;
    private static final ObjectMapper M = new ObjectMapper();

    private static DocumentOutput sample() {
        LinkedHashMap<String, FieldResult> fields = new LinkedHashMap<>();
        fields.put("zeta", FieldResult.extracted(F.textNode("MK"), Confidence.HIGH,
                List.of(new Provenance("Mrs M.K.", 276, 284)), null));
        fields.put("alpha", FieldResult.extracted(new DoubleNode(54.0), Confidence.LOW,
                List.of(new Provenance("54-year-old", 288, 299)), "inferred"));
        fields.put("mid", FieldResult.unknown("not stated"));
        fields.put("conf", FieldResult.conflict("a vs b"));
        return new DocumentOutput("D01", "1.0", "provider/model", List.of("multiple_patients"),
                List.of(new CaseOutput(0, "Mrs M.K.", fields)));
    }

    @Test
    void roundTrip(@TempDir Path dir) throws Exception {
        DocumentOutput o = sample();
        OutputWriter.write(o, dir);
        assertThat(OutputWriter.read(dir.resolve("D01.json"))).isEqualTo(o);
    }

    @Test
    void snakeCaseKeysNullsOmittedAndLowerCaseEnums() throws Exception {
        JsonNode root = M.readTree(OutputWriter.toJson(sample()));
        assertThat(root.has("document_id")).isTrue();
        assertThat(root.has("catalog_version")).isTrue();
        JsonNode c = root.get("cases").get(0);
        assertThat(c.has("case_index")).isTrue();
        JsonNode f = c.get("fields");
        assertThat(f.get("zeta").has("note")).isFalse();
        assertThat(f.get("zeta").get("status").asText()).isEqualTo("extracted");
        assertThat(f.get("zeta").get("confidence").asText()).isEqualTo("high");
        assertThat(f.get("zeta").get("provenance").get(0).has("page")).isFalse();
        assertThat(names(f.get("mid"))).containsExactly("note", "status");
        assertThat(f.get("conf").get("status").asText()).isEqualTo("conflict");
    }

    @Test
    void fieldsKeepInsertionOrder() throws Exception {
        JsonNode root = M.readTree(OutputWriter.toJson(sample()));
        List<String> keys = new ArrayList<>();
        root.get("cases").get(0).get("fields").fieldNames().forEachRemaining(keys::add);
        assertThat(keys).containsExactly("zeta", "alpha", "mid", "conf");
    }

    @Test
    void integralNumbersAreIntegers() {
        String json = OutputWriter.toJson(sample());
        assertThat(json).contains("\"value\" : 54,").doesNotContain("54.0");
        FieldResult r = FieldResult.extracted(new DoubleNode(2.5), Confidence.HIGH,
                List.of(new Provenance("q", 0, 1)), null);
        assertThat(r.value().isDouble()).isTrue();
    }

    @Test
    void endsWithNewlineAndIsDeterministic(@TempDir Path dir) throws Exception {
        assertThat(OutputWriter.toJson(sample())).endsWith("}\n");
        OutputWriter.write(sample(), dir);
        byte[] a = Files.readAllBytes(dir.resolve("D01.json"));
        OutputWriter.write(sample(), dir);
        assertThat(Files.readAllBytes(dir.resolve("D01.json"))).isEqualTo(a);
        assertThat(OutputWriter.toJson(sample())).doesNotContain("\r");
    }

    @Test
    void emptyFlagsAndCasesStillSerialise() throws Exception {
        JsonNode root = M.readTree(OutputWriter.toJson(new DocumentOutput("D02", "1.0", null, null, List.of())));
        assertThat(root.get("flags").isArray()).isTrue();
        assertThat(root.get("flags")).isEmpty();
        assertThat(root.get("cases").isArray()).isTrue();
        assertThat(root.has("model")).isFalse();
    }

    @Test
    void confidenceMinAndParse() {
        assertThat(Confidence.min(Confidence.HIGH, Confidence.LOW)).isEqualTo(Confidence.LOW);
        assertThat(Confidence.min(Confidence.MEDIUM, Confidence.HIGH)).isEqualTo(Confidence.MEDIUM);
        assertThat(Confidence.parse("High")).contains(Confidence.HIGH);
        assertThat(Confidence.parse("bogus")).isEmpty();
        assertThat(Confidence.parse(null)).isEmpty();
    }

    @Test
    void validatesStructurallyAgainstSchema() throws Exception {
        JsonNode schema = M.readTree(Path.of("../schema/extraction.schema.json").toFile());
        JsonNode doc = M.readTree(OutputWriter.toJson(sample()));
        JsonNode defs = schema.get("definitions");
        checkObject(doc, schema, "document");
        for (JsonNode c : doc.get("cases")) {
            checkObject(c, schema.get("properties").get("cases").get("items"), "case");
            for (JsonNode fr : c.get("fields")) {
                checkObject(fr, defs.get("fieldResult"), "field");
                if (fr.has("provenance")) {
                    for (JsonNode p : fr.get("provenance")) {
                        checkObject(p, defs.get("provenance"), "provenance");
                    }
                }
            }
        }
    }

    private static void checkObject(JsonNode node, JsonNode schema, String level) {
        Set<String> allowed = new TreeSet<>(names(schema.get("properties")));
        for (JsonNode r : schema.get("required")) {
            assertThat(node.has(r.asText())).as(level + " requires " + r.asText()).isTrue();
        }
        assertThat(names(node)).as(level + " keys").isSubsetOf(allowed);
    }

    private static List<String> names(JsonNode n) {
        List<String> out = new ArrayList<>();
        Iterator<String> it = n.fieldNames();
        it.forEachRemaining(out::add);
        out.sort(null);
        return out;
    }
}
