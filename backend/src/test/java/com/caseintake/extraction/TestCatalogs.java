package com.caseintake.extraction;

import com.caseintake.catalog.Catalog;
import com.caseintake.catalog.FieldDef;
import com.caseintake.catalog.FieldType;
import com.caseintake.catalog.OptionDef;
import com.caseintake.catalog.SectionDef;
import com.caseintake.catalog.Validation;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

final class TestCatalogs {
    private static final Validation NONE = new Validation(null, null, null);

    private TestCatalogs() {}

    static Catalog base() {
        return new Catalog("t1",
                List.of(new SectionDef("first", "First section"), new SectionDef("second", "Second section")),
                List.of(
                        new FieldDef("alpha_code", "Alpha code", "first", FieldType.CODED,
                                List.of(new OptionDef("a_one", "Alpha one"), new OptionDef("a_two", "Alpha two")),
                                NONE, "Pick the alpha."),
                        new FieldDef("beta_when", "Beta date", "second", FieldType.DATE, List.of(), NONE,
                                "When beta happened."),
                        new FieldDef("gamma_tags", "Gamma tags", "first", FieldType.STRING_LIST, List.of(), NONE,
                                null),
                        new FieldDef("delta_n", "Delta count", "second", FieldType.INTEGER, List.of(),
                                new Validation(null, new BigDecimal("1"), new BigDecimal("9")), null),
                        new FieldDef("epsilon_set", "Epsilon set", "second", FieldType.CODED_MULTI,
                                List.of(new OptionDef("e_x", "Ex"), new OptionDef("e_y", "Why")), NONE, null),
                        new FieldDef("zeta_text", "Zeta text", "first", FieldType.STRING, List.of(),
                                new Validation("^[A-Z]{2}$", null, null), null),
                        new FieldDef("eta_amount", "Eta amount", "first", FieldType.NUMBER, List.of(),
                                new Validation(null, new BigDecimal("0.5"), null), null)),
                null);
    }

    static Catalog withExtraField() {
        Catalog c = base();
        List<FieldDef> fields = new ArrayList<>(c.fields());
        fields.add(new FieldDef("omega_new", "Omega label", "second", FieldType.CODED,
                List.of(new OptionDef("o_yes", "Omega yes"), new OptionDef("o_no", "Omega no")), NONE,
                "Omega guidance text."));
        return new Catalog(c.version(), c.sections(), List.copyOf(fields), null);
    }
}
