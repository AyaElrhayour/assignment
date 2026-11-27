package com.caseintake.injection;

import com.caseintake.text.DocumentText;
import com.caseintake.text.Span;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * Finds regions of a document that address automated systems or try to steer extraction. Detection
 * is done in code, independent of the model. A region is the whole paragraph containing a match;
 * paragraphs are separated by blank lines or rule lines (3+ of - = _ *).
 */
public final class InjectionDetector {
    private static final String RESOURCE = "/injection-patterns.txt";
    private static final int FLAGS = Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;
    private static final Pattern RULE_LINE = Pattern.compile("[-=_*]{3,}");

    /** Strong markers fire alone; an addressee fires only together with a command in the same paragraph. */
    record Rules(List<Pattern> strong, List<Pattern> addressee, List<Pattern> command) {}

    private static final String ADDRESSEE = "@addressee ";
    private static final String COMMAND = "@command ";

    private final Rules rules;

    public InjectionDetector(List<Pattern> strong) {
        this(new Rules(List.copyOf(strong), List.of(), List.of()));
    }

    InjectionDetector(Rules rules) {
        this.rules = rules;
    }

    public static InjectionDetector fromClasspath() {
        try (InputStream in = InjectionDetector.class.getResourceAsStream(RESOURCE)) {
            if (in == null) {
                throw new IllegalStateException("missing classpath resource " + RESOURCE);
            }
            String body = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            return new InjectionDetector(parsePatterns(body.lines().toList()));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * One regex per line; blank lines and '#' lines are ignored. A line starting with "@addressee " or
     * "@command " feeds the combined rule; any other line is a standalone marker.
     */
    static Rules parsePatterns(List<String> lines) {
        List<Pattern> strong = new ArrayList<>();
        List<Pattern> addressee = new ArrayList<>();
        List<Pattern> command = new ArrayList<>();
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i).strip();
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            List<Pattern> target = strong;
            if (line.startsWith(ADDRESSEE)) {
                target = addressee;
                line = line.substring(ADDRESSEE.length());
            } else if (line.startsWith(COMMAND)) {
                target = command;
                line = line.substring(COMMAND.length());
            }
            try {
                target.add(Pattern.compile(line, FLAGS));
            } catch (PatternSyntaxException e) {
                throw new IllegalArgumentException(
                        "invalid injection pattern at line " + (i + 1) + ": " + e.getDescription(), e);
            }
        }
        return new Rules(strong, addressee, command);
    }

    private static boolean anyFind(List<Pattern> ps, String s) {
        return ps.stream().anyMatch(p -> p.matcher(s).find());
    }

    private boolean flagged(String para) {
        return anyFind(rules.strong(), para)
                || (anyFind(rules.addressee(), para) && anyFind(rules.command(), para));
    }

    public List<Span> detect(DocumentText text) {
        String raw = text.raw();
        List<int[]> paragraphs = paragraphs(raw);
        TreeSet<Integer> hit = new TreeSet<>();
        for (int i = 0; i < paragraphs.size(); i++) {
            // Patterns run per paragraph, so '^' means paragraph start, not a hard-wrapped line start.
            if (flagged(raw.substring(paragraphs.get(i)[0], paragraphs.get(i)[1]))) {
                hit.add(i);
            }
        }
        List<Span> spans = new ArrayList<>();
        for (int i : hit) {
            int[] para = paragraphs.get(i);
            int s = raw.codePointCount(0, para[0]);
            int e = s + raw.codePointCount(para[0], para[1]);
            spans.add(new Span(s, e));
        }
        spans.sort(Comparator.comparingInt(Span::start));
        List<Span> merged = new ArrayList<>();
        for (Span s : spans) {
            if (!merged.isEmpty() && merged.get(merged.size() - 1).overlaps(s)) {
                Span last = merged.remove(merged.size() - 1);
                merged.add(new Span(last.start(), Math.max(last.end(), s.end())));
            } else {
                merged.add(s);
            }
        }
        return merged;
    }

    /** Trimmed paragraph ranges as UTF-16 [start, end) pairs. */
    private static List<int[]> paragraphs(String raw) {
        List<int[]> out = new ArrayList<>();
        int paraStart = -1;
        int paraEnd = -1;
        int pos = 0;
        while (pos <= raw.length()) {
            int nl = raw.indexOf('\n', pos);
            int lineEnd = nl < 0 ? raw.length() : nl;
            String line = raw.substring(pos, lineEnd);
            String trimmed = line.strip();
            boolean boundary = trimmed.isEmpty() || RULE_LINE.matcher(trimmed).matches();
            if (boundary) {
                if (paraStart >= 0) {
                    out.add(new int[] {paraStart, paraEnd});
                    paraStart = -1;
                }
            } else {
                int lead = line.indexOf(trimmed.charAt(0));
                int s = pos + lead;
                if (paraStart < 0) {
                    paraStart = s;
                }
                paraEnd = s + trimmed.length();
            }
            if (nl < 0) {
                break;
            }
            pos = nl + 1;
        }
        if (paraStart >= 0) {
            out.add(new int[] {paraStart, paraEnd});
        }
        return out;
    }
}
