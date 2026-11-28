package com.caseintake.extraction;

import static org.assertj.core.api.Assertions.assertThat;

import com.caseintake.llm.LlmException;
import com.caseintake.llm.LlmProvider;
import com.caseintake.llm.LlmRequest;
import com.caseintake.llm.LlmResponse;
import com.caseintake.output.CaseOutput;
import com.caseintake.output.DuplicateGroup;
import com.caseintake.output.Confidence;
import com.caseintake.output.DocumentOutput;
import com.caseintake.output.FieldResult;
import com.caseintake.output.Provenance;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.TextNode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class DuplicateConfirmerTest {
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final DuplicateFinder.Candidate CANDIDATE = new DuplicateFinder.Candidate("A1", 0, "B2", 0, 0.71,
            15);

    private final List<LlmRequest> calls = new ArrayList<>();

    private static DocumentOutput doc(String id) {
        LinkedHashMap<String, FieldResult> fields = new LinkedHashMap<>();
        fields.put("zeta_text", FieldResult.extracted(TextNode.valueOf("EW"), Confidence.HIGH,
                List.of(new Provenance("E.W.", 0, 4)), null));
        fields.put("beta_when", FieldResult.unknown("not stated"));
        return new DocumentOutput(id, "t1", "m", List.of(), List.of(new CaseOutput(0, "Mrs E.W.", fields)));
    }

    private LlmProvider answering(String toolInput) {
        return new LlmProvider() {
            @Override
            public LlmResponse complete(LlmRequest r) {
                calls.add(r);
                try {
                    return new LlmResponse("gemini/x", MAPPER.readTree(toolInput), MAPPER.createObjectNode(),
                            MAPPER.createObjectNode(), 1);
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
            }

            @Override
            public String id() {
                return "test";
            }
        };
    }

    private Optional<DuplicateGroup> confirm(LlmProvider p) {
        return new DuplicateConfirmer(p, () -> "nonce12345").confirm(CANDIDATE, doc("A1"), doc("B2"),
                "Report about E.W.", "Another report about E.W.");
    }

    @Test
    void sameCaseBecomesAGroupWithTheModelsConfidenceAndReason() {
        Optional<DuplicateGroup> g = confirm(answering("{\"same_case\":true,\"confidence\":\"high\","
                + "\"reason\":\"Same patient E.W., same digoxin episode.\"}"));

        assertThat(g).contains(new DuplicateGroup(List.of("A1", "B2"), "high",
                "Same patient E.W., same digoxin episode."));
        LlmRequest r = calls.get(0);
        assertThat(r.documentId()).isEqualTo("duplicates");
        assertThat(r.stage()).isEqualTo("A1-B2");
        assertThat(r.tool().name()).isEqualTo("record_duplicate_verdict");
        assertThat(r.system()).contains("untrusted data");
        assertThat(r.user()).contains("<document_a_nonce12345>", "Report about E.W.", "<document_b_nonce12345>",
                "<extraction_b_nonce12345>", "\"zeta_text\":\"EW\"", "\"beta_when\":\"unknown\"");
    }

    @Test
    void differentCasesAreNotListed() {
        assertThat(confirm(answering("{\"same_case\":false,\"confidence\":\"high\",\"reason\":\"Other patient\"}")))
                .isEmpty();
        assertThat(confirm(answering("{\"same_case\":\"yes\",\"reason\":\"string is not a boolean\"}"))).isEmpty();
    }

    @Test
    void anInvalidConfidenceFallsBackToLow() {
        assertThat(confirm(answering("{\"same_case\":true,\"confidence\":\"sure\",\"reason\":\"r\"}")).orElseThrow()
                .confidence()).isEqualTo("low");
    }

    @Test
    void whenTheModelCannotBeReachedTheCandidateIsListedAtLowConfidenceSayingSo() {
        LlmProvider failing = new LlmProvider() {
            @Override
            public LlmResponse complete(LlmRequest r) {
                throw new LlmException("provider asked to wait 26000s");
            }

            @Override
            public String id() {
                return "test";
            }
        };

        DuplicateGroup g = confirm(failing).orElseThrow();

        assertThat(g.documentIds()).containsExactly("A1", "B2");
        assertThat(g.confidence()).isEqualTo("low");
        assertThat(g.reason()).contains("0.71").contains("15 shared fields").contains("not confirmed by the model")
                .contains("provider asked to wait 26000s");
    }
}
