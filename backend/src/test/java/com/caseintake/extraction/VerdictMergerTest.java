package com.caseintake.extraction;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.IntNode;
import com.fasterxml.jackson.databind.node.TextNode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class VerdictMergerTest {

    private static RawField extracted(JsonNode value, String confidence, String... quotes) {
        return new RawField("extracted", value, confidence, List.of(quotes), null);
    }

    private static RawExtraction draft(RawField delta, RawField beta) {
        LinkedHashMap<String, RawField> fields = new LinkedHashMap<>();
        fields.put("delta_n", delta);
        fields.put("beta_when", beta);
        return new RawExtraction(List.of(), null, List.of(new RawCase("P1", fields)));
    }

    private static RawExtraction draft() {
        return draft(extracted(IntNode.valueOf(54), "medium", "54-year-old"),
                extracted(TextNode.valueOf("2024-03-02"), "high", "2 March 2024"));
    }

    private static Verification verdicts(Map<String, FieldVerdict> fields) {
        return new Verification(List.of(), List.of(new CaseVerdict(0, "case_ok", null, fields)));
    }

    private static FieldVerdict verdict(String verdict, String confidence, JsonNode value, String note,
            String... quotes) {
        return new FieldVerdict(verdict, confidence, value, List.of(quotes), note);
    }

    private static RawField mergedDelta(FieldVerdict v) {
        return VerdictMerger.merge(draft(), verdicts(Map.of("delta_n", v))).cases().get(0).fields().get("delta_n");
    }

    @Test
    void confirmKeepsTheField() {
        RawExtraction d = draft();

        RawField merged = mergedDelta(verdict("confirm", null, null, null));

        assertThat(merged).isEqualTo(d.cases().get(0).fields().get("delta_n"));
    }

    @Test
    void missingVerdictForAFieldIsConfirm() {
        RawExtraction d = draft();

        RawExtraction merged = VerdictMerger.merge(d, verdicts(Map.of()));

        assertThat(merged.cases()).isEqualTo(d.cases());
    }

    @Test
    void unrecognisedOrNullVerdictIsConfirm() {
        RawExtraction d = draft();

        assertThat(mergedDelta(verdict(null, "low", null, null))).isEqualTo(d.cases().get(0).fields().get("delta_n"));
        assertThat(mergedDelta(verdict("approve", "low", null, null)))
                .isEqualTo(d.cases().get(0).fields().get("delta_n"));
    }

    @Test
    void lowerConfidenceToLowSetsLow() {
        RawField merged = mergedDelta(verdict("lower_confidence", "low", null, "age computed"));

        assertThat(merged.confidence()).isEqualTo("low");
        assertThat(merged.status()).isEqualTo("extracted");
        assertThat(merged.value().intValue()).isEqualTo(54);
        assertThat(merged.quotes()).containsExactly("54-year-old");
        assertThat(merged.note()).isEqualTo("age computed");
    }

    @Test
    void lowerConfidenceNeverRaises() {
        assertThat(mergedDelta(verdict("lower_confidence", "high", null, null)).confidence()).isEqualTo("medium");
    }

    @Test
    void lowerConfidenceWithoutATargetLowersOneStep() {
        assertThat(mergedDelta(verdict("lower_confidence", null, null, null)).confidence()).isEqualTo("low");
        RawExtraction merged = VerdictMerger.merge(draft(),
                verdicts(Map.of("beta_when", verdict("lower_confidence", null, null, null))));
        assertThat(merged.cases().get(0).fields().get("beta_when").confidence()).isEqualTo("medium");
    }

    @Test
    void verifierNoteIsAddedToTheDraftNote() {
        LinkedHashMap<String, RawField> fields = new LinkedHashMap<>();
        fields.put("delta_n", new RawField("extracted", IntNode.valueOf(54), "high", List.of("54"), "stated"));
        RawExtraction d = new RawExtraction(List.of(), null, List.of(new RawCase("P1", fields)));

        RawExtraction merged = VerdictMerger.merge(d,
                verdicts(Map.of("delta_n", verdict("lower_confidence", "medium", null, "ambiguous"))));

        assertThat(merged.cases().get(0).fields().get("delta_n").note()).isEqualTo("stated; ambiguous");
    }

    @Test
    void toUnknownClearsTheValueAndUsesTheVerifierReason() {
        RawField merged = mergedDelta(verdict("to_unknown", null, null, "age belongs to the reporter"));

        assertThat(merged.status()).isEqualTo("unknown");
        assertThat(merged.value()).isNull();
        assertThat(merged.confidence()).isNull();
        assertThat(merged.quotes()).isEmpty();
        assertThat(merged.note()).isEqualTo("age belongs to the reporter");
    }

    @Test
    void toUnknownWithoutAReasonStillHasANote() {
        assertThat(mergedDelta(verdict("to_unknown", null, null, null)).note()).isNotBlank();
    }

    @Test
    void toConflictClearsTheValueAndListsCandidates() {
        RawField merged = mergedDelta(verdict("to_conflict", null, IntNode.valueOf(45),
                "45 in the narrative, 54 in the form", "45 years", "54-year-old"));

        assertThat(merged.status()).isEqualTo("conflict");
        assertThat(merged.value()).isNull();
        assertThat(merged.confidence()).isNull();
        assertThat(merged.quotes()).containsExactly("45 years", "54-year-old");
        assertThat(merged.note()).contains("45 in the narrative, 54 in the form").contains("54").contains("45");
    }

    @Test
    void toConflictWithoutVerifierQuotesKeepsTheDraftQuotesAndNamesTheDraftCandidate() {
        RawField merged = mergedDelta(verdict("to_conflict", null, null, null));

        assertThat(merged.status()).isEqualTo("conflict");
        assertThat(merged.quotes()).containsExactly("54-year-old");
        assertThat(merged.note()).contains("54");
    }

    @Test
    void correctReplacesValueAndQuotesWithTheLowerConfidence() {
        RawField merged = mergedDelta(verdict("correct", "high", IntNode.valueOf(45), "misread", "45 years"));

        assertThat(merged.status()).isEqualTo("extracted");
        assertThat(merged.value().intValue()).isEqualTo(45);
        assertThat(merged.quotes()).containsExactly("45 years");
        assertThat(merged.confidence()).isEqualTo("medium");
        assertThat(merged.note()).isEqualTo("misread");
    }

    @Test
    void correctKeepsTheVerifierConfidenceWhenLower() {
        assertThat(mergedDelta(verdict("correct", "low", IntNode.valueOf(45), null, "45")).confidence())
                .isEqualTo("low");
    }

    @Test
    void correctOfAnUnknownDraftUsesTheVerifierConfidence() {
        RawExtraction d = draft(new RawField("unknown", null, null, List.of(), "not found"),
                extracted(TextNode.valueOf("2024-03-02"), "high", "2 March 2024"));

        RawExtraction merged = VerdictMerger.merge(d,
                verdicts(Map.of("delta_n", verdict("correct", "medium", IntNode.valueOf(45), null, "45 years"))));

        RawField f = merged.cases().get(0).fields().get("delta_n");
        assertThat(f.status()).isEqualTo("extracted");
        assertThat(f.confidence()).isEqualTo("medium");
    }

    @Test
    void correctWithoutAValueBecomesUnknown() {
        RawField merged = mergedDelta(verdict("correct", "high", null, null, "45 years"));

        assertThat(merged.status()).isEqualTo("unknown");
        assertThat(merged.value()).isNull();
        assertThat(merged.note()).isNotBlank();
    }

    @Test
    void verdictForAFieldNotInTheDraftIsIgnored() {
        RawExtraction d = draft();

        RawExtraction merged = VerdictMerger.merge(d,
                verdicts(Map.of("gamma_tags", verdict("correct", "high", TextNode.valueOf("x"), null, "x"))));

        assertThat(merged.cases().get(0).fields().keySet()).containsExactly("delta_n", "beta_when");
    }

    @Test
    void fieldOrderIsKept() {
        RawExtraction merged = VerdictMerger.merge(draft(),
                verdicts(Map.of("delta_n", verdict("to_unknown", null, null, "x"))));

        assertThat(merged.cases().get(0).fields().keySet()).containsExactly("delta_n", "beta_when");
    }

    @Test
    void notACaseRemovesTheCaseAndKeepsTheOthers() {
        RawCase first = draft().cases().get(0);
        RawCase second = new RawCase("P2", first.fields());
        RawExtraction d = new RawExtraction(List.of(), null, List.of(first, second));

        RawExtraction merged = VerdictMerger.merge(d, new Verification(List.of(),
                List.of(new CaseVerdict(0, "not_a_case", "reporter, not patient", Map.of()))));

        assertThat(merged.cases()).extracting(RawCase::label).containsExactly("P2");
        assertThat(merged.noCaseReason()).isNull();
    }

    @Test
    void removingEveryCaseSetsTheNoCaseReason() {
        RawExtraction merged = VerdictMerger.merge(draft(), new Verification(List.of(),
                List.of(new CaseVerdict(0, "not_a_case", "no adverse event described", Map.of()))));

        assertThat(merged.cases()).isEmpty();
        assertThat(merged.noCaseReason()).isEqualTo("no adverse event described");
    }

    @Test
    void removingEveryCaseWithoutAReasonStillGivesOne() {
        RawExtraction merged = VerdictMerger.merge(draft(),
                new Verification(List.of(), List.of(new CaseVerdict(0, "not_a_case", null, Map.of()))));

        assertThat(merged.noCaseReason()).isNotBlank();
    }

    @Test
    void firstVerdictForACaseIndexWins() {
        RawExtraction merged = VerdictMerger.merge(draft(), new Verification(List.of(), List.of(
                new CaseVerdict(0, "case_ok", null, Map.of()),
                new CaseVerdict(0, "not_a_case", "dup", Map.of()))));

        assertThat(merged.cases()).hasSize(1);
    }

    @Test
    void caseVerdictForAnIndexOutsideTheDraftIsIgnored() {
        RawExtraction d = draft();

        RawExtraction merged = VerdictMerger.merge(d,
                new Verification(List.of(), List.of(new CaseVerdict(3, "not_a_case", "x", Map.of()))));

        assertThat(merged.cases()).isEqualTo(d.cases());
    }

    @Test
    void draftWithNoCasesKeepsItsReason() {
        RawExtraction d = new RawExtraction(List.of("no_adverse_event"), "no event", List.of());

        RawExtraction merged = VerdictMerger.merge(d, new Verification(List.of(), List.of()));

        assertThat(merged.noCaseReason()).isEqualTo("no event");
        assertThat(merged.cases()).isEmpty();
    }

    @Test
    void documentFlagsAreUnioned() {
        RawExtraction d = new RawExtraction(List.of("multiple_patients"), null, draft().cases());

        RawExtraction merged = VerdictMerger.merge(d,
                new Verification(List.of("possible_duplicate", "multiple_patients"), List.of()));

        assertThat(merged.documentFlags()).containsExactly("multiple_patients", "possible_duplicate");
    }

    @Test
    void absentVerificationReturnsTheDraft() {
        RawExtraction d = draft();

        assertThat(VerdictMerger.merge(d, null)).isEqualTo(d);
    }
}
