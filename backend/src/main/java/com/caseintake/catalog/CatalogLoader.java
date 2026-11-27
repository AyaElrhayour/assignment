package com.caseintake.catalog;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public final class CatalogLoader {
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private CatalogLoader() {}

    public static Catalog load(Path path) {
        JsonNode root;
        try {
            root = MAPPER.readTree(path.toFile());
        } catch (IOException e) {
            throw new CatalogException("cannot read catalog " + path + ": " + e.getMessage(), e);
        }
        if (root == null || !root.isObject()) {
            throw new CatalogException("catalog " + path + " is not a JSON object");
        }
        List<SectionDef> sections = new ArrayList<>();
        for (JsonNode s : root.path("sections")) {
            sections.add(new SectionDef(text(s, "id"), text(s, "label")));
        }
        List<FieldDef> fields = new ArrayList<>();
        for (JsonNode f : root.path("fields")) {
            fields.add(parseField(f));
        }
        return new Catalog(text(root, "catalog_version"), List.copyOf(sections), List.copyOf(fields), root);
    }

    private static FieldDef parseField(JsonNode f) {
        String id = text(f, "id");
        if (id == null) {
            throw new CatalogException("catalog field without id");
        }
        String typeName = text(f, "type");
        FieldType type;
        try {
            type = FieldType.fromJson(typeName);
        } catch (CatalogException e) {
            throw new CatalogException("field " + id + ": unknown type " + typeName, e);
        }
        List<OptionDef> options = new ArrayList<>();
        for (JsonNode o : f.path("options")) {
            options.add(new OptionDef(text(o, "code"), text(o, "label")));
        }
        JsonNode v = f.path("validation");
        Validation validation = new Validation(text(v, "pattern"), decimal(v, "min"), decimal(v, "max"));
        return new FieldDef(id, text(f, "label"), text(f, "section"), type, List.copyOf(options), validation,
                text(f, "guidance"));
    }

    private static String text(JsonNode n, String key) {
        JsonNode v = n.get(key);
        return v == null || v.isNull() ? null : v.asText();
    }

    private static BigDecimal decimal(JsonNode n, String key) {
        JsonNode v = n.get(key);
        return v == null || !v.isNumber() ? null : v.decimalValue();
    }
}
