package com.caseintake.text;

/** Half-open range of Unicode code points. */
public record Span(int start, int end) {
    public Span {
        if (start < 0 || end <= start) {
            throw new IllegalArgumentException("invalid span [" + start + ":" + end + "]");
        }
    }

    public boolean overlaps(Span o) {
        return start < o.end && o.start < end;
    }

    public boolean within(Span o) {
        return o.start <= start && end <= o.end;
    }
}
