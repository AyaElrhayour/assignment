package com.caseintake.catalog;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ValueValidatorTest {
    private static final ObjectMapper M = new ObjectMapper();
    private static final List<OptionDef> OPTS = List.of(
            new OptionDef("none", "None"), new OptionDef("death", "Death"), new OptionDef("hosp", "Hospitalisation"));

    private static FieldDef field(FieldType t, Validation v) {
        return new FieldDef("f", "F", "s", t, OPTS, v, null);
    }

    private static Validation val(String pattern, String min, String max) {
        return new Validation(pattern, min == null ? null : new BigDecimal(min),
                max == null ? null : new BigDecimal(max));
    }

    private static Optional<String> run(FieldDef f, String json) throws Exception {
        return ValueValidator.validate(f, M.readTree(json));
    }

    /** Columns: type, pattern, min, max, value JSON, expected reason fragment (empty = valid). */
    @ParameterizedTest(name = "{0} {4} -> [{5}]")
    @CsvSource(delimiter = '|', nullValues = "NULL", value = {
            "STRING|^[A-Z]{1,4}$|NULL|NULL|\"MK\"|",
            "STRING|^[A-Z]{1,4}$|NULL|NULL|\"M.K.\"|does not match pattern ^[A-Z]{1,4}$",
            "STRING|^[A-Z]{1,4}$|NULL|NULL|5|string expected",
            "STRING|^[A-Z]{1,2}|NULL|NULL|\"AB-x\"|",
            "INTEGER|NULL|0|120|54|",
            "INTEGER|NULL|0|120|54.0|",
            "INTEGER|NULL|0|120|54.5|integer expected",
            "INTEGER|NULL|0|120|121|above max 120",
            "INTEGER|NULL|0|120|-1|below min 0",
            "INTEGER|NULL|0|120|true|number expected",
            "INTEGER|NULL|0|120|\"54\"|number expected",
            "NUMBER|NULL|0|NULL|0.25|",
            "NUMBER|NULL|0|NULL|-1|below min 0",
            "DATE|NULL|NULL|NULL|\"2026-03-02\"|",
            "DATE|NULL|NULL|NULL|\"02/03/2026\"|ISO date YYYY-MM-DD expected",
            "DATE|NULL|NULL|NULL|20260302|ISO date YYYY-MM-DD expected",
            "CODED|NULL|NULL|NULL|\"death\"|",
            "CODED|NULL|NULL|NULL|\"Death\"|not an option code",
            "CODED_MULTI|NULL|NULL|NULL|[\"none\"]|",
            "CODED_MULTI|NULL|NULL|NULL|[\"death\",\"hosp\"]|",
            "CODED_MULTI|NULL|NULL|NULL|[]|non-empty list of option codes expected",
            "CODED_MULTI|NULL|NULL|NULL|[\"none\",\"death\"]|'none' must stand alone",
            "CODED_MULTI|NULL|NULL|NULL|[\"bogus\"]|not option codes",
            "STRING_LIST|NULL|NULL|NULL|[]|",
            "STRING_LIST|NULL|NULL|NULL|[\"a\",1]|list of strings expected",
            "STRING_LIST|^[a-z ]+$|NULL|NULL|[\"rash\",\"lip swelling\"]|",
            "STRING_LIST|^[a-z ]+$|NULL|NULL|[\"rash\",\"Lip-swelling\"]|does not match pattern ^[a-z ]+$",
            "DATE|^2026|NULL|NULL|\"2026-03-02\"|",
            "DATE|^2026|NULL|NULL|\"2025-03-02\"|does not match pattern ^2026",
    })
    void mirrorsCheckPy(FieldType type, String pattern, String min, String max, String json, String expected)
            throws Exception {
        Optional<String> reason = run(field(type, val(pattern, min, max)), json);
        if (expected == null || expected.isEmpty()) {
            assertThat(reason).isEmpty();
        } else {
            assertThat(reason).hasValueSatisfying(r -> assertThat(r).contains(expected));
        }
    }
}
