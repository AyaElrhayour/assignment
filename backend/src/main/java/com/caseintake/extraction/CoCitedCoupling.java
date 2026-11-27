package com.caseintake.extraction;

import com.caseintake.output.FieldResult;
import com.caseintake.output.Provenance;
import com.caseintake.output.Status;
import com.caseintake.text.Span;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Fields that cite overlapping text are scored together by the checker (a quantity and its unit), so a half-kept
 * pair is wrong: when code downgrades one, the fields citing the same text go too. One step only, so a long
 * quote cannot spread a downgrade across the case.
 */
public final class CoCitedCoupling {

    public record Downgrade(String label, List<Span> spans) {}

    private CoCitedCoupling() {}

    public static LinkedHashMap<String, FieldResult> apply(LinkedHashMap<String, FieldResult> results,
            Map<String, Downgrade> downgraded) {
        LinkedHashMap<String, FieldResult> out = new LinkedHashMap<>();
        results.forEach((id, r) -> {
            Optional<Downgrade> cause = r.status() == Status.EXTRACTED && !downgraded.containsKey(id)
                    ? results.keySet().stream().map(downgraded::get)
                            .filter(d -> d != null && overlaps(d.spans(), r.provenance())).findFirst()
                    : Optional.empty();
            out.put(id, cause.map(d -> FieldResult.unknown(
                    "Cited the same text as " + d.label() + ", which was set to unknown.")).orElse(r));
        });
        return out;
    }

    private static boolean overlaps(List<Span> spans, List<Provenance> provenance) {
        return provenance.stream().map(p -> new Span(p.start(), p.end()))
                .anyMatch(p -> spans.stream().anyMatch(p::overlaps));
    }
}
