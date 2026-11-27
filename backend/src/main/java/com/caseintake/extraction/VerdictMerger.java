package com.caseintake.extraction;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public final class VerdictMerger {
    private static final List<String> RANK = List.of("low", "medium", "high");

    private VerdictMerger() {}

    public static RawExtraction merge(RawExtraction draft, Verification v) {
        if (v == null) {
            return draft;
        }
        Map<Integer, CaseVerdict> byIndex = new HashMap<>();
        for (CaseVerdict cv : v.cases()) {
            byIndex.putIfAbsent(cv.caseIndex(), cv);
        }
        List<RawCase> draftCases = draft.cases() == null ? List.of() : draft.cases();
        List<RawCase> kept = new ArrayList<>();
        List<String> removalReasons = new ArrayList<>();
        for (int i = 0; i < draftCases.size(); i++) {
            RawCase c = draftCases.get(i);
            CaseVerdict cv = byIndex.get(i);
            if (cv == null) {
                kept.add(c);
            } else if ("not_a_case".equals(cv.verdict())) {
                removalReasons.add(cv.reason() == null ? "verifier found no case" : cv.reason());
            } else {
                kept.add(mergeCase(c, cv.fields()));
            }
        }
        String noCaseReason = draft.noCaseReason();
        if (kept.isEmpty() && !draftCases.isEmpty()) {
            noCaseReason = removalReasons.stream().distinct().collect(Collectors.joining("; "));
        }
        LinkedHashSet<String> flags = new LinkedHashSet<>();
        if (draft.documentFlags() != null) {
            flags.addAll(draft.documentFlags());
        }
        flags.addAll(v.documentFlags());
        return new RawExtraction(List.copyOf(flags), noCaseReason, kept);
    }

    private static RawCase mergeCase(RawCase c, Map<String, FieldVerdict> verdicts) {
        if (c.fields() == null) {
            return c;
        }
        LinkedHashMap<String, RawField> fields = new LinkedHashMap<>();
        c.fields().forEach((id, f) -> {
            FieldVerdict fv = verdicts.get(id);
            fields.put(id, fv == null ? f : mergeField(f, fv));
        });
        return new RawCase(c.label(), fields);
    }

    private static RawField mergeField(RawField f, FieldVerdict v) {
        if (v.verdict() == null) {
            return f;
        }
        return switch (v.verdict()) {
            case "lower_confidence" -> new RawField(f.status(), f.value(), lowered(f.confidence(), v.confidence()),
                    f.quotes(), joinNotes(f.note(), v.note()));
            case "to_unknown" -> unknown(v.note() == null ? "verifier marked the value unknown" : v.note());
            case "to_conflict" -> conflict(f, v);
            case "correct" -> v.value() == null
                    ? unknown(joinNotes("verifier correction gave no value", v.note()))
                    : new RawField("extracted", v.value(), min(f.confidence(), v.confidence()), v.quotes(),
                            v.note());
            default -> f;
        };
    }

    private static RawField unknown(String note) {
        return new RawField("unknown", null, null, List.of(), note);
    }

    private static RawField conflict(RawField f, FieldVerdict v) {
        String candidates = Stream.of(f.value(), v.value()).filter(Objects::nonNull).map(VerdictMerger::display)
                .distinct().collect(Collectors.joining(", "));
        String note = joinNotes(v.note(), candidates.isEmpty() ? null : "candidates: " + candidates);
        List<String> quotes = v.quotes().isEmpty() ? f.quotes() : v.quotes();
        return new RawField("conflict", null, null, quotes, note == null ? "verifier found conflicting values" : note);
    }

    private static String lowered(String draft, String target) {
        int d = rank(draft);
        if (d < 0) {
            return draft;
        }
        int t = rank(target);
        return RANK.get(t < 0 ? Math.max(0, d - 1) : Math.min(d, t));
    }

    private static String min(String a, String b) {
        int ra = rank(a);
        int rb = rank(b);
        if (ra < 0) {
            return rb < 0 ? null : b;
        }
        return rb < 0 ? a : RANK.get(Math.min(ra, rb));
    }

    private static int rank(String confidence) {
        return confidence == null ? -1 : RANK.indexOf(confidence);
    }

    private static String display(JsonNode value) {
        return value.isTextual() ? value.asText() : value.toString();
    }

    private static String joinNotes(String a, String b) {
        if (a == null) {
            return b;
        }
        return b == null ? a : a + "; " + b;
    }
}
