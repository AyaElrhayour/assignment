package com.caseintake.extraction;

import static org.assertj.core.api.Assertions.assertThat;

import com.caseintake.output.Confidence;
import com.caseintake.output.FieldResult;
import com.caseintake.output.Provenance;
import com.caseintake.output.Status;
import com.caseintake.text.Span;
import com.fasterxml.jackson.databind.node.TextNode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class CoCitedCouplingTest {

    private static FieldResult extracted(int start, int end) {
        return FieldResult.extracted(TextNode.valueOf("v"), Confidence.HIGH,
                List.of(new Provenance("q".repeat(end - start), start, end)), null);
    }

    private static LinkedHashMap<String, FieldResult> results() {
        LinkedHashMap<String, FieldResult> r = new LinkedHashMap<>();
        r.put("kappa_amount", FieldResult.unknown("Value \"x\" failed catalog validation: number expected."));
        r.put("lambda_unit", extracted(10, 16));
        r.put("mu_far", extracted(40, 50));
        r.put("nu_unknown", FieldResult.unknown("not stated"));
        return r;
    }

    @Test
    void extractedFieldCitingTheSameTextAsADowngradedFieldBecomesUnknown() {
        LinkedHashMap<String, FieldResult> out = CoCitedCoupling.apply(results(),
                Map.of("kappa_amount", new CoCitedCoupling.Downgrade("Kappa amount", List.of(new Span(10, 13)))));

        FieldResult unit = out.get("lambda_unit");
        assertThat(unit.status()).isEqualTo(Status.UNKNOWN);
        assertThat(unit.note()).isEqualTo("Cited the same text as Kappa amount, which was set to unknown.");
    }

    @Test
    void nonOverlappingFieldsAreUnaffected() {
        LinkedHashMap<String, FieldResult> in = results();

        LinkedHashMap<String, FieldResult> out = CoCitedCoupling.apply(in,
                Map.of("kappa_amount", new CoCitedCoupling.Downgrade("Kappa amount", List.of(new Span(10, 13)))));

        assertThat(out.get("mu_far")).isEqualTo(in.get("mu_far"));
        assertThat(out.get("nu_unknown")).isEqualTo(in.get("nu_unknown"));
        assertThat(out.get("kappa_amount")).isEqualTo(in.get("kappa_amount"));
        assertThat(out.keySet()).containsExactly("kappa_amount", "lambda_unit", "mu_far", "nu_unknown");
    }

    @Test
    void touchingSpansDoNotCouple() {
        LinkedHashMap<String, FieldResult> out = CoCitedCoupling.apply(results(),
                Map.of("kappa_amount", new CoCitedCoupling.Downgrade("Kappa amount", List.of(new Span(5, 10)))));

        assertThat(out.get("lambda_unit").status()).isEqualTo(Status.EXTRACTED);
    }

    @Test
    void noDowngradesChangeNothing() {
        LinkedHashMap<String, FieldResult> in = results();

        assertThat(CoCitedCoupling.apply(in, Map.of())).isEqualTo(in);
    }

    @Test
    void downgradeWithoutSpansCouplesNothing() {
        LinkedHashMap<String, FieldResult> out = CoCitedCoupling.apply(results(),
                Map.of("kappa_amount", new CoCitedCoupling.Downgrade("Kappa amount", List.of())));

        assertThat(out.get("lambda_unit").status()).isEqualTo(Status.EXTRACTED);
    }

    @Test
    void couplingDoesNotCascade() {
        LinkedHashMap<String, FieldResult> in = results();
        in.put("xi_chained", extracted(14, 30));

        LinkedHashMap<String, FieldResult> out = CoCitedCoupling.apply(in,
                Map.of("kappa_amount", new CoCitedCoupling.Downgrade("Kappa amount", List.of(new Span(10, 13)))));

        assertThat(out.get("lambda_unit").status()).isEqualTo(Status.UNKNOWN);
        assertThat(out.get("xi_chained").status()).isEqualTo(Status.EXTRACTED);
    }
}
