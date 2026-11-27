package com.caseintake.output;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import java.util.Locale;

public enum Status {
    EXTRACTED, UNKNOWN, CONFLICT;

    @JsonValue
    public String json() {
        return name().toLowerCase(Locale.ROOT);
    }

    @JsonCreator
    public static Status fromJson(String s) {
        return valueOf(s.toUpperCase(Locale.ROOT));
    }
}
