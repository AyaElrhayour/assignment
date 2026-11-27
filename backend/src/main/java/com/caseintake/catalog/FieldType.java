package com.caseintake.catalog;

public enum FieldType {
    STRING("string"),
    INTEGER("integer"),
    NUMBER("number"),
    DATE("date"),
    CODED("coded"),
    CODED_MULTI("coded_multi"),
    STRING_LIST("string_list");

    private final String json;

    FieldType(String json) {
        this.json = json;
    }

    public String json() {
        return json;
    }

    public static FieldType fromJson(String s) {
        for (FieldType t : values()) {
            if (t.json.equals(s)) {
                return t;
            }
        }
        throw new CatalogException("unknown field type: " + s);
    }
}
