package com.caseintake.extraction;

import static org.assertj.core.api.Assertions.assertThat;

import com.caseintake.catalog.Catalog;
import com.caseintake.output.CaseOutput;
import com.caseintake.output.Confidence;
import com.caseintake.output.DocumentOutput;
import com.caseintake.output.FieldResult;
import com.caseintake.output.Provenance;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class DuplicateFinderTest {
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private final Catalog catalog = TestCatalogs.base();

    private static JsonNode json(String s) {
        try {
            return MAPPER.readTree(s);
        } catch (Exception e) {
            throw new IllegalArgumentException(e);
        }
    }

    private static FieldResult v(String valueJson) {
        return FieldResult.extracted(json(valueJson), Confidence.HIGH, List.of(new Provenance("q", 0, 1)), null);
    }

    private static DocumentOutput doc(String id, Map<String, String> values) {
        LinkedHashMap<String, FieldResult> fields = new LinkedHashMap<>();
        values.forEach((k, val) -> fields.put(k, val == null ? FieldResult.unknown(null) : v(val)));
        return new DocumentOutput(id, "t1", "m", List.of(), List.of(new CaseOutput(0, "P", fields)));
    }

    private static Map<String, String> patient(String code, String date, String tags, String n, String text) {
        LinkedHashMap<String, String> m = new LinkedHashMap<>();
        m.put("alpha_code", code);
        m.put("beta_when", date);
        m.put("gamma_tags", tags);
        m.put("delta_n", n);
        m.put("zeta_text", text);
        return m;
    }

    private final DocumentOutput other1 = doc("O1", patient("\"a_one\"", "\"2024-01-01\"", "[\"x\"]", "1", "\"AA\""));
    private final DocumentOutput other2 = doc("O2", patient("\"a_one\"", "\"2024-02-02\"", "[\"y\"]", "2", "\"BB\""));

    @Test
    void twoReportsWithTheSameValuesAreACandidate() {
        DocumentOutput a = doc("A1", patient("\"a_two\"", "\"2025-05-06\"", "[\"Rash\", \"itch\"]", "7", "\"EW\""));
        DocumentOutput b = doc("B2", patient("\"a_two\"", "\"2025-05-06\"", "[\"itch\", \"rash \"]", "7.0", "\"ew\""));

        List<DuplicateFinder.Candidate> found = DuplicateFinder.candidates(catalog, List.of(a, b, other1, other2));

        assertThat(found).hasSize(1);
        DuplicateFinder.Candidate c = found.get(0);
        assertThat(List.of(c.docA(), c.docB())).containsExactly("A1", "B2");
        assertThat(c.score()).isEqualTo(1.0);
        assertThat(c.shared()).isEqualTo(5);
    }

    @Test
    void sharingOnlyCommonValuesLikeADrugAndAReactionIsNotACandidate() {
        DocumentOutput a = doc("A1", patient("\"a_two\"", "\"2025-05-06\"", "[\"rash\"]", "7", "\"EW\""));
        DocumentOutput b = doc("B2", patient("\"a_two\"", "\"2023-11-30\"", "[\"rash\"]", "3", "\"KM\""));

        assertThat(DuplicateFinder.candidates(catalog, List.of(a, b, other1, other2))).isEmpty();
    }

    @Test
    void tooFewSharedFieldsIsNotACandidate() {
        Map<String, String> sparse = patient("\"a_two\"", null, null, null, "\"EW\"");
        DocumentOutput a = doc("A1", sparse);
        DocumentOutput b = doc("B2", sparse);

        assertThat(DuplicateFinder.candidates(catalog, List.of(a, b))).isEmpty();
    }

    @Test
    void casesInTheSameDocumentAreNeverCompared() {
        Map<String, String> same = patient("\"a_two\"", "\"2025-05-06\"", "[\"rash\"]", "7", "\"EW\"");
        LinkedHashMap<String, FieldResult> fields = new LinkedHashMap<>();
        same.forEach((k, val) -> fields.put(k, v(val)));
        DocumentOutput twoCases = new DocumentOutput("A1", "t1", "m", List.of(),
                List.of(new CaseOutput(0, "P", fields), new CaseOutput(1, "Q", fields)));

        assertThat(DuplicateFinder.candidates(catalog, List.of(twoCases))).isEmpty();
    }

    @Test
    void documentsWithoutCasesAreSkipped() {
        DocumentOutput none = new DocumentOutput("N1", "t1", "m", List.of("no_adverse_event"), List.of());

        assertThat(DuplicateFinder.candidates(catalog, List.of(none, other1))).isEmpty();
    }
}
