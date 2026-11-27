package com.caseintake.llm;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.Locale;
import java.util.Map;

/**
 * Gemini's documented function parameters are an OpenAPI subset: one upper-case type, "nullable" instead of a type
 * list, no additionalProperties, item counts as strings. Validation stays in code either way.
 */
final class GeminiSchema {
    private static final JsonNodeFactory F = JsonNodeFactory.instance;

    private GeminiSchema() {}

    static ObjectNode toParameters(JsonNode schema) {
        ObjectNode out = F.objectNode();
        JsonNode type = schema.get("type");
        if (type != null && type.isArray()) {
            for (JsonNode t : type) {
                if ("null".equals(t.asText())) {
                    out.put("nullable", true);
                } else {
                    out.put("type", t.asText().toUpperCase(Locale.ROOT));
                }
            }
        } else if (type != null) {
            out.put("type", type.asText().toUpperCase(Locale.ROOT));
        }
        copy(schema, out, "description", "enum", "required", "minimum", "maximum", "pattern");
        for (String count : new String[] {"minItems", "maxItems"}) {
            if (schema.has(count)) {
                out.put(count, schema.get(count).asText());
            }
        }
        if (schema.has("items")) {
            out.set("items", toParameters(schema.get("items")));
        }
        if (schema.has("properties")) {
            ObjectNode props = out.putObject("properties");
            ArrayNode order = F.arrayNode();
            for (Map.Entry<String, JsonNode> e : schema.get("properties").properties()) {
                props.set(e.getKey(), toParameters(e.getValue()));
                order.add(e.getKey());
            }
            out.set("propertyOrdering", order);
        }
        return out;
    }

    private static void copy(JsonNode from, ObjectNode to, String... keys) {
        for (String k : keys) {
            if (from.has(k)) {
                to.set(k, from.get(k).deepCopy());
            }
        }
    }
}
