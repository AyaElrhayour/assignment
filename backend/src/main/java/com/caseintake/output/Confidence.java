package com.caseintake.output;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import java.util.Locale;
import java.util.Optional;

/** Declared lowest first so that ordinal order is confidence order. */
public enum Confidence {
    LOW, MEDIUM, HIGH;

    public static Confidence min(Confidence a, Confidence b) {
        return a.compareTo(b) <= 0 ? a : b;
    }

    public static Optional<Confidence> parse(String s) {
        if (s == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(valueOf(s.trim().toUpperCase(Locale.ROOT)));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    @JsonValue
    public String json() {
        return name().toLowerCase(Locale.ROOT);
    }

    @JsonCreator
    static Confidence fromJson(String s) {
        return valueOf(s.toUpperCase(Locale.ROOT));
    }
}
