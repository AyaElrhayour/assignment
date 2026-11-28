package com.caseintake.extraction;

import com.caseintake.catalog.Catalog;
import com.caseintake.catalog.FieldDef;
import com.caseintake.output.CaseOutput;
import com.caseintake.output.DocumentOutput;
import com.caseintake.output.FieldResult;
import com.caseintake.output.Status;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;

/**
 * Candidate duplicate cases across documents, from the catalog fields both extracted. Each agreeing or disagreeing
 * value is weighted by how rare it is among all cases (an IDF), so a shared rare value (initials, a date) counts far
 * more than a shared common one (a sex, a route): two reports that only share a drug or a reaction stay apart.
 */
public final class DuplicateFinder {
    static final double MIN_SCORE = 0.6;
    static final int MIN_SHARED = 4;

    public record Candidate(String docA, int caseA, String docB, int caseB, double score, int shared) {}

    private record Case(String doc, CaseOutput output, Map<String, String> keys) {}

    private DuplicateFinder() {}

    public static List<Candidate> candidates(Catalog catalog, List<DocumentOutput> documents) {
        List<Case> cases = new ArrayList<>();
        for (DocumentOutput d : documents) {
            for (CaseOutput c : d.cases()) {
                cases.add(new Case(d.documentId(), c, keys(catalog, c)));
            }
        }
        Map<String, Integer> frequency = new HashMap<>();
        cases.forEach(c -> c.keys().forEach((field, key) -> frequency.merge(field + "\u0000" + key, 1, Integer::sum)));
        int total = cases.size();

        Map<String, Candidate> best = new LinkedHashMap<>();
        for (int i = 0; i < cases.size(); i++) {
            for (int j = i + 1; j < cases.size(); j++) {
                Case a = cases.get(i);
                Case b = cases.get(j);
                if (a.doc().equals(b.doc())) {
                    continue;
                }
                double agree = 0;
                double disagree = 0;
                int shared = 0;
                for (Map.Entry<String, String> e : a.keys().entrySet()) {
                    String other = b.keys().get(e.getKey());
                    if (other == null) {
                        continue;
                    }
                    shared++;
                    double wa = weight(frequency, total, e.getKey(), e.getValue());
                    if (e.getValue().equals(other)) {
                        agree += wa;
                    } else {
                        disagree += (wa + weight(frequency, total, e.getKey(), other)) / 2;
                    }
                }
                double score = agree + disagree == 0 ? 0 : agree / (agree + disagree);
                if (shared < MIN_SHARED || score < MIN_SCORE) {
                    continue;
                }
                boolean ordered = a.doc().compareTo(b.doc()) < 0;
                Case first = ordered ? a : b;
                Case second = ordered ? b : a;
                Candidate c = new Candidate(first.doc(), first.output().caseIndex(), second.doc(),
                        second.output().caseIndex(), score, shared);
                best.merge(first.doc() + "\u0000" + second.doc(), c, (x, y) -> x.score() >= y.score() ? x : y);
            }
        }
        return best.values().stream()
                .sorted(Comparator.comparing(Candidate::docA).thenComparing(Candidate::docB)).toList();
    }

    private static double weight(Map<String, Integer> frequency, int total, String field, String key) {
        return Math.log((total + 1.0) / frequency.getOrDefault(field + "\u0000" + key, 1));
    }

    private static Map<String, String> keys(Catalog catalog, CaseOutput c) {
        Map<String, String> keys = new LinkedHashMap<>();
        for (FieldDef f : catalog.fields()) {
            FieldResult r = c.fields().get(f.id());
            if (r != null && r.status() == Status.EXTRACTED && r.value() != null) {
                keys.put(f.id(), key(r.value()));
            }
        }
        return keys;
    }

    /** Equal values compare equal regardless of case, surrounding spaces, number formatting and list order. */
    static String key(JsonNode value) {
        if (value.isTextual()) {
            return value.asText().strip().toLowerCase(Locale.ROOT);
        }
        if (value.isNumber()) {
            return value.decimalValue().stripTrailingZeros().toPlainString();
        }
        if (value.isArray()) {
            TreeSet<String> items = new TreeSet<>();
            value.forEach(v -> items.add(key(v)));
            return items.toString();
        }
        return value.toString();
    }
}
