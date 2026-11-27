package com.caseintake.catalog;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.List;
import java.util.Optional;

/** Parsed field catalog. {@code raw} is the whole catalog JSON, served by the API untouched. */
public record Catalog(String version, List<SectionDef> sections, List<FieldDef> fields, JsonNode raw) {
    public Optional<FieldDef> field(String id) {
        return fields.stream().filter(f -> f.id().equals(id)).findFirst();
    }
}
