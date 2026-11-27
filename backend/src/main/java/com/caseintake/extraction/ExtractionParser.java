package com.caseintake.extraction;

import com.caseintake.llm.LlmException;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

public final class ExtractionParser {

    private ExtractionParser() {}

    public static RawExtraction parse(JsonNode toolInput) {
        requireObject(toolInput, ToolSchemaBuilder.EXTRACTION_TOOL);
        List<RawCase> cases = new ArrayList<>();
        for (JsonNode c : array(toolInput.get("cases"))) {
            if (c.isObject()) {
                cases.add(new RawCase(text(c.get("label")), fields(c.get("fields"), ExtractionParser::field)));
            }
        }
        return new RawExtraction(documentFlags(toolInput), text(toolInput.get("no_case_reason")), cases);
    }

    private static RawField field(JsonNode f) {
        return new RawField(text(f.get("status")), value(f), text(f.get("confidence")), quotes(f),
                text(f.get("note")));
    }

    static void requireObject(JsonNode toolInput, String toolName) {
        if (toolInput == null || !toolInput.isObject()) {
            throw new LlmException(toolName + " input is not a JSON object");
        }
    }

    static List<String> documentFlags(JsonNode toolInput) {
        LinkedHashSet<String> flags = new LinkedHashSet<>();
        for (JsonNode f : array(toolInput.get("document_flags"))) {
            String flag = text(f);
            if (flag != null && ToolSchemaBuilder.DOCUMENT_FLAGS.contains(flag)) {
                flags.add(flag);
            }
        }
        return List.copyOf(flags);
    }

    static <T> LinkedHashMap<String, T> fields(JsonNode fields, Function<JsonNode, T> perField) {
        LinkedHashMap<String, T> out = new LinkedHashMap<>();
        if (fields != null && fields.isObject()) {
            for (Map.Entry<String, JsonNode> e : fields.properties()) {
                out.put(e.getKey(), perField.apply(e.getValue()));
            }
        }
        return out;
    }

    static JsonNode value(JsonNode field) {
        JsonNode v = field.get("value");
        return v == null || v.isNull() ? null : v;
    }

    static List<String> quotes(JsonNode field) {
        List<String> out = new ArrayList<>();
        for (JsonNode q : array(field.get("quotes"))) {
            if (q.isTextual()) {
                out.add(q.asText());
            }
        }
        return out;
    }

    static String text(JsonNode n) {
        return n != null && n.isTextual() ? n.asText() : null;
    }

    static Iterable<JsonNode> array(JsonNode n) {
        return n != null && n.isArray() ? n : List.of();
    }
}
