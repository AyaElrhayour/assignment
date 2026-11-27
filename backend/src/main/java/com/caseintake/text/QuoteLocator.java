package com.caseintake.text;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalInt;

/** Finds a model-supplied quote in the document, returning a code-point span. */
public final class QuoteLocator {
    private static final int MIN_LENGTH = 3;

    private final String normalised;
    /** For each UTF-16 char of {@code normalised}, the code-point index it came from. */
    private final int[] origin;

    public QuoteLocator(DocumentText text) {
        StringBuilder sb = new StringBuilder();
        List<Integer> org = new ArrayList<>();
        String raw = text.raw();
        int cpIndex = 0;
        boolean lastSpace = false;
        for (int i = 0; i < raw.length(); ) {
            int cp = raw.codePointAt(i);
            i += Character.charCount(cp);
            if (isSpace(cp)) {
                if (!lastSpace) {
                    sb.append(' ');
                    org.add(cpIndex);
                    lastSpace = true;
                }
            } else {
                String f = fold(cp);
                for (int k = 0; k < f.length(); k++) {
                    org.add(cpIndex);
                }
                sb.append(f);
                lastSpace = false;
            }
            cpIndex++;
        }
        this.normalised = sb.toString();
        this.origin = org.stream().mapToInt(Integer::intValue).toArray();
    }

    public Optional<Span> locate(String quote, OptionalInt nearCodePoint) {
        String q = normalise(quote);
        String stripped = stripTrailingDots(q);
        if (stripped.length() < MIN_LENGTH) {
            return Optional.empty();
        }
        // Prefer a match that keeps the quote's own trailing period, so the span covers it.
        if (!q.equals(stripped)) {
            Optional<Span> exact = find(q, nearCodePoint);
            if (exact.isPresent()) {
                return exact;
            }
        }
        return find(stripped, nearCodePoint);
    }

    private Optional<Span> find(String q, OptionalInt near) {
        int best = -1;
        long bestDist = Long.MAX_VALUE;
        for (int idx = normalised.indexOf(q); idx >= 0; idx = normalised.indexOf(q, idx + 1)) {
            if (near.isEmpty()) {
                best = idx;
                break;
            }
            long dist = Math.abs((long) origin[idx] - near.getAsInt());
            if (dist < bestDist) {
                bestDist = dist;
                best = idx;
            }
        }
        if (best < 0) {
            return Optional.empty();
        }
        return Optional.of(new Span(origin[best], origin[best + q.length() - 1] + 1));
    }

    private static String normalise(String s) {
        StringBuilder sb = new StringBuilder();
        boolean lastSpace = false;
        for (int i = 0; i < s.length(); ) {
            int cp = s.codePointAt(i);
            i += Character.charCount(cp);
            if (isSpace(cp)) {
                if (!lastSpace) {
                    sb.append(' ');
                    lastSpace = true;
                }
            } else {
                sb.append(fold(cp));
                lastSpace = false;
            }
        }
        return sb.toString().strip();
    }

    private static String stripTrailingDots(String s) {
        int e = s.length();
        while (e > 0 && s.charAt(e - 1) == '.') {
            e--;
        }
        return s.substring(0, e).strip();
    }

    private static boolean isSpace(int cp) {
        return Character.isWhitespace(cp) || Character.isSpaceChar(cp);
    }

    private static String fold(int cp) {
        if (cp == '–' || cp == '—') {
            return "-";
        }
        if (cp == '’') {
            return "'";
        }
        return new String(Character.toChars(cp)).toLowerCase(Locale.ROOT);
    }
}
