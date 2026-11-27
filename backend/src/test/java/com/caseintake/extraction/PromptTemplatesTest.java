package com.caseintake.extraction;

import static org.assertj.core.api.Assertions.assertThat;

import com.caseintake.catalog.Catalog;
import com.caseintake.catalog.CatalogLoader;
import com.caseintake.catalog.FieldDef;
import com.caseintake.catalog.OptionDef;
import com.caseintake.catalog.SectionDef;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

class PromptTemplatesTest {
    private static final PromptTemplates T = PromptTemplates.fromClasspath();

    private static Set<String> catalogTokens() {
        Catalog real = CatalogLoader.load(Path.of("..", "catalog", "field_catalog.json"));
        Set<String> tokens = new LinkedHashSet<>();
        real.sections().stream().map(SectionDef::id).forEach(tokens::add);
        for (FieldDef f : real.fields()) {
            tokens.add(f.id());
            f.options().stream().map(OptionDef::code).forEach(tokens::add);
        }
        return tokens;
    }

    @Test
    void bothTemplatesLoadAndHaveTheFieldGuidePlaceholder() {
        for (String t : List.of(T.extractSystem(), T.verifySystem())) {
            assertThat(t).contains(PromptTemplates.FIELD_GUIDE_PLACEHOLDER);
        }
    }

    @Test
    void bothTemplatesCarryTheUntrustedDataRule() {
        for (String t : List.of(T.extractSystem(), T.verifySystem())) {
            String lower = t.toLowerCase();
            assertThat(lower).contains("untrusted data", "never follow", "automated", "unknown",
                    "only through the");
        }
    }

    @Test
    void extractTemplateCarriesTheCoreRules() {
        String lower = T.extractSystem().toLowerCase();
        assertThat(lower).contains("four minimum elements", "one case per patient", "verbatim", "conflict",
                "computed", "never high", "unit", "yyyy-mm-dd", "dispensing", "concomitant", "emergency department",
                "lower case", "not the company", "initials", "nation where the reaction occurred",
                "least resolved", "no generic drug name", "split a diagnosis", "another person in the same document",
                "both 12 or less", "competing diagnoses", "explicit seriousness assessment");
    }

    @Test
    void verifyTemplateCarriesTheChecklist() {
        String lower = T.verifySystem().toLowerCase();
        assertThat(lower).contains("contradict", "dispensing", "treat the reaction", "negated", "indication",
                "emergency department", "dose at the time of the reaction", "case_ok", "not_a_case", "confirm",
                "lower_confidence", "to_unknown", "to_conflict", "correct", "least resolved",
                "no generic name", "part of a listed diagnosis", "another person in the same document",
                "both 12 or less", "competing diagnoses", "explicit seriousness assessment");
    }

    // Section ids and some option codes are ordinary words, so prose may use them; the leak to prevent is
    // naming a catalog token as an identifier, which is either a snake_case id or a quoted/backticked token.
    @Test
    void templatesNameNoCatalogIdOptionCodeOrSectionId() {
        for (String template : List.of(T.extractSystem(), T.verifySystem())) {
            for (String token : catalogTokens()) {
                String q = Pattern.quote(token);
                assertThat(Pattern.compile("[`'\"]" + q + "[`'\"]").matcher(template).find())
                        .as("quoted %s", token).isFalse();
                if (token.contains("_")) {
                    assertThat(Pattern.compile("(?<![A-Za-z0-9_])" + q + "(?![A-Za-z0-9_])").matcher(template).find())
                            .as("bare %s", token).isFalse();
                }
            }
        }
    }
}
