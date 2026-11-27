package com.caseintake.text;

/** Document text addressed by Unicode code points. */
public final class DocumentText {
    private final String raw;
    private final int length;

    public DocumentText(String raw) {
        this.raw = raw;
        this.length = raw.codePointCount(0, raw.length());
    }

    public String raw() {
        return raw;
    }

    public int length() {
        return length;
    }

    public String slice(Span s) {
        if (s.end() > length) {
            throw new IndexOutOfBoundsException("span " + s + " beyond length " + length);
        }
        int from = raw.offsetByCodePoints(0, s.start());
        int to = raw.offsetByCodePoints(from, s.end() - s.start());
        return raw.substring(from, to);
    }
}
