package com.caseintake.extraction;

import com.caseintake.output.Flags;
import com.caseintake.llm.LlmException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;

public final class ExtractionParser {
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private ExtractionParser() {}

    public static RawExtraction parse(JsonNode toolInput) {
        requireObject(toolInput, ToolSchemaBuilder.EXTRACTION_TOOL);
        List<RawCase> cases = new ArrayList<>();
        for (JsonNode c : container(toolInput.get("cases"), JsonNode::isArray, "cases")) {
            JsonNode decoded = container(c, JsonNode::isObject, "a case");
            JsonNode fields = container(decoded.get("fields"), JsonNode::isObject, "case fields");
            cases.add(new RawCase(text(decoded.get("label")), fields(fields, ExtractionParser::field)));
        }
        List<String> flags = documentFlags(toolInput);
        String reason = text(toolInput.get("no_case_reason"));
        if (cases.isEmpty() && !flags.contains(Flags.NO_ADVERSE_EVENT) && (reason == null || reason.isBlank())) {
            throw new LlmException("no case and no reason given for it");
        }
        return new RawExtraction(flags, reason, cases);
    }

    /**
     * A container of the wrong JSON type fails the call so it is retried, instead of reading as empty: an empty
     * case list would otherwise pass as a confident "no case". A container sent as JSON text is decoded first.
     */
    static JsonNode container(JsonNode node, Predicate<JsonNode> expected, String what) {
        JsonNode n = node;
        if (n != null && n.isTextual()) {
            try {
                n = MAPPER.readTree(n.asText());
            } catch (JsonProcessingException e) {
                throw new LlmException(what + " is text that is not valid JSON");
            }
        }
        if (n == null || !expected.test(n)) {
            throw new LlmException(what + " missing or of the wrong type");
        }
        return n;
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
