package com.caseintake.catalog;

import com.fasterxml.jackson.databind.JsonNode;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** Validates a value against its field definition; mirrors tools/check.py Catalog.validate. */
public final class ValueValidator {
    private static final Pattern ISO_DATE = Pattern.compile("^\\d{4}-\\d{2}-\\d{2}$");

    private ValueValidator() {}

    public static Optional<String> validate(FieldDef f, JsonNode value) {
        Validation v = f.validation() == null ? new Validation(null, null, null) : f.validation();
        switch (f.type()) {
            case STRING -> {
                if (value == null || !value.isTextual()) {
                    return Optional.of("string expected");
                }
                if (v.pattern() != null && !Pattern.compile(v.pattern()).matcher(value.asText()).lookingAt()) {
                    return Optional.of("does not match pattern " + v.pattern());
                }
            }
            case INTEGER, NUMBER -> {
                if (value == null || !value.isNumber()) {
                    return Optional.of("number expected");
                }
                BigDecimal n = value.decimalValue();
                if (f.type() == FieldType.INTEGER && n.stripTrailingZeros().scale() > 0) {
                    return Optional.of("integer expected");
                }
                if (v.min() != null && n.compareTo(v.min()) < 0) {
                    return Optional.of("below min " + v.min().toPlainString());
                }
                if (v.max() != null && n.compareTo(v.max()) > 0) {
                    return Optional.of("above max " + v.max().toPlainString());
                }
            }
            case DATE -> {
                if (value == null || !value.isTextual() || !ISO_DATE.matcher(value.asText()).lookingAt()) {
                    return Optional.of("ISO date YYYY-MM-DD expected");
                }
            }
            case CODED -> {
                if (value == null || !value.isTextual() || !codes(f).contains(value.asText())) {
                    return Optional.of("not an option code: " + show(value));
                }
            }
            case CODED_MULTI -> {
                if (value == null || !value.isArray() || value.isEmpty()) {
                    return Optional.of("non-empty list of option codes expected");
                }
                Set<String> codes = codes(f);
                StringBuilder bad = new StringBuilder();
                boolean none = false;
                for (JsonNode x : value) {
                    if (!x.isTextual() || !codes.contains(x.asText())) {
                        bad.append(bad.length() == 0 ? "" : ", ").append(show(x));
                    } else if (x.asText().equals("none")) {
                        none = true;
                    }
                }
                if (bad.length() > 0) {
                    return Optional.of("not option codes: [" + bad + "]");
                }
                if (none && value.size() > 1) {
                    return Optional.of("'none' must stand alone");
                }
            }
            case STRING_LIST -> {
                if (value == null || !value.isArray()) {
                    return Optional.of("list of strings expected");
                }
                for (JsonNode x : value) {
                    if (!x.isTextual()) {
                        return Optional.of("list of strings expected");
                    }
                }
            }
        }
        return Optional.empty();
    }

    private static Set<String> codes(FieldDef f) {
        return f.options().stream().map(OptionDef::code).collect(Collectors.toSet());
    }

    private static String show(JsonNode x) {
        return x == null ? "null" : x.isTextual() ? "'" + x.asText() + "'" : x.toString();
    }
}
