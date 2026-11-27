package com.caseintake.api;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** A short reviewer-facing title from a document's own header lines; generic, no document-specific wording. */
public final class TitleExtractor {
    private static final int MAX_LENGTH = 120;
    private static final int HEADING_WINDOW = 8;
    private static final Pattern SUBJECT = Pattern.compile("(?i)^\\s*subject\\s*:\\s*(.+)$");
    private static final Pattern RE = Pattern.compile("(?i)^\\s*re\\s*:\\s*(.+)$");
    private static final Pattern HEADER = Pattern.compile("(?i)^\\s*(from|to|cc|bcc|date|sent)\\s*:.*");
    private static final Pattern DATE_ONLY = Pattern.compile("(?i)^[\\s\\d/.,:-]*(?:\\d{1,2}\\s+)?"
            + "(?:jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)[a-z]*\\.?(?:\\s+\\d{1,2},?)?\\s+\\d{4}\\s*$"
            + "|^\\s*\\d{1,4}[/.-]\\d{1,2}[/.-]\\d{1,4}\\s*$");
    private static final Pattern WIDE_GAP = Pattern.compile("\\s{3,}");

    private TitleExtractor() {}

    public static String title(String text) {
        if (text == null) {
            return null;
        }
        List<String> lines = text.lines().map(String::strip).filter(l -> !l.isBlank()).toList();
        return first(lines, SUBJECT)
                .or(() -> first(lines, RE))
                .or(() -> lines.stream().limit(HEADING_WINDOW).filter(TitleExtractor::isHeading).findFirst())
                .or(() -> lines.stream().filter(l -> !HEADER.matcher(l).matches() && !DATE_ONLY.matcher(l).matches())
                        .findFirst())
                .map(TitleExtractor::firstColumn)
                .map(TitleExtractor::shorten)
                .orElse(null);
    }

    private static Optional<String> first(List<String> lines, Pattern p) {
        for (String l : lines) {
            Matcher m = p.matcher(l);
            if (m.matches()) {
                return Optional.of(m.group(1).strip());
            }
        }
        return Optional.empty();
    }

    private static boolean isHeading(String fullLine) {
        String line = firstColumn(fullLine);
        String letters = line.replaceAll("[^\\p{L}]", "");
        return line.strip().split("\\s+").length >= 2 && letters.length() >= 4
                && letters.equals(letters.toUpperCase(Locale.ROOT));
    }

    private static String firstColumn(String line) {
        return WIDE_GAP.split(line.strip(), 2)[0];
    }

    private static String shorten(String s) {
        String t = s.strip();
        return t.codePointCount(0, t.length()) <= MAX_LENGTH ? t
                : t.substring(0, t.offsetByCodePoints(0, MAX_LENGTH - 1)).strip() + "…";
    }
}
