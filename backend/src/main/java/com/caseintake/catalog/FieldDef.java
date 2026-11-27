package com.caseintake.catalog;

import java.util.List;

public record FieldDef(
        String id,
        String label,
        String section,
        FieldType type,
        List<OptionDef> options,
        Validation validation,
        String guidance) {}
