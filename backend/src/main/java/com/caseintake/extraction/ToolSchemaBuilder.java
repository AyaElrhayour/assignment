package com.caseintake.extraction;

import com.caseintake.catalog.Catalog;
import com.caseintake.catalog.FieldDef;
import com.caseintake.catalog.OptionDef;
import com.caseintake.catalog.Validation;
import com.caseintake.llm.ToolSpec;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.math.BigDecimal;
import java.util.List;
import java.util.function.Function;

public final class ToolSchemaBuilder {
    public static final String EXTRACTION_TOOL = "record_extraction";
    public static final String VERIFICATION_TOOL = "record_verification";
    public static final List<String> DOCUMENT_FLAGS = List.of("no_adverse_event", "multiple_patients",
            "possible_duplicate");
    public static final List<String> STATUSES = List.of("extracted", "unknown", "conflict");
    public static final List<String> CONFIDENCES = List.of("high", "medium", "low");
    public static final List<String> FIELD_VERDICTS = List.of("confirm", "lower_confidence", "to_unknown",
            "to_conflict", "correct");
    public static final List<String> CASE_VERDICTS = List.of("case_ok", "not_a_case");
    static final String ISO_DATE_PATTERN = "^\\d{4}-\\d{2}-\\d{2}$";

    private static final JsonNodeFactory F = JsonNodeFactory.instance;

    private ToolSchemaBuilder() {}

    public static ToolSpec extraction(Catalog c) {
        ObjectNode caseItem = object();
        ObjectNode caseProps = caseItem.putObject("properties");
        caseProps.set("label", string("Short reviewer-facing label for the patient, using only details the "
                + "document gives."));
        caseProps.set("fields", fieldsObject(c, ToolSchemaBuilder::extractionField));
        required(caseItem, "label", "fields");

        ObjectNode schema = object();
        ObjectNode props = schema.putObject("properties");
        props.set("document_flags", documentFlags());
        ObjectNode reason = props.putObject("no_case_reason");
        reason.putArray("type").add("string").add("null");
        reason.put("description", "When cases is empty: which minimum element is missing. Otherwise null.");
        props.set("cases", array(caseItem));
        required(schema, "document_flags", "no_case_reason", "cases");
        return new ToolSpec(EXTRACTION_TOOL,
                "Record every case in the document with a status for every catalog field.", schema);
    }

    public static ToolSpec verification(Catalog c) {
        ObjectNode caseItem = object();
        ObjectNode caseProps = caseItem.putObject("properties");
        caseProps.putObject("case_index").put("type", "integer")
                .put("description", "Index of the draft case being checked, starting at 0.");
        caseProps.set("verdict", stringEnum(CASE_VERDICTS));
        caseProps.set("reason", string("Why the case is not a case; required with not_a_case."));
        caseProps.set("fields", fieldsObject(c, ToolSchemaBuilder::verificationField));
        required(caseItem, "case_index", "verdict", "fields");

        ObjectNode schema = object();
        ObjectNode props = schema.putObject("properties");
        props.set("document_flags", documentFlags());
        props.set("cases", array(caseItem));
        required(schema, "document_flags", "cases");
        return new ToolSpec(VERIFICATION_TOOL,
                "Record a verdict for every draft case and every catalog field of it.", schema);
    }

    private static ObjectNode fieldsObject(Catalog c, Function<FieldDef, ObjectNode> perField) {
        ObjectNode fields = object();
        ObjectNode props = fields.putObject("properties");
        ArrayNode req = fields.putArray("required");
        for (FieldDef f : c.fields()) {
            props.set(f.id(), perField.apply(f));
            req.add(f.id());
        }
        fields.put("additionalProperties", false);
        return fields;
    }

    private static ObjectNode extractionField(FieldDef f) {
        ObjectNode o = object();
        ObjectNode p = o.putObject("properties");
        p.set("status", stringEnum(STATUSES));
        p.set("value", valueSchema(f));
        p.set("confidence", stringEnum(CONFIDENCES));
        p.set("quotes", quotes());
        p.set("note", string("Conflict candidates, or why the value is unknown or needed interpretation."));
        required(o, "status", "quotes");
        return o;
    }

    private static ObjectNode verificationField(FieldDef f) {
        ObjectNode o = object();
        ObjectNode p = o.putObject("properties");
        p.set("verdict", stringEnum(FIELD_VERDICTS));
        p.set("confidence", stringEnum(CONFIDENCES));
        p.set("value", valueSchema(f));
        p.set("quotes", quotes());
        p.set("note", string("Reason for any verdict other than confirm; candidates for to_conflict."));
        required(o, "verdict");
        return o;
    }

    static ObjectNode valueSchema(FieldDef f) {
        Validation v = f.validation() == null ? new Validation(null, null, null) : f.validation();
        return switch (f.type()) {
            case STRING -> {
                ObjectNode s = F.objectNode().put("type", "string");
                if (v.pattern() != null) {
                    s.put("pattern", v.pattern());
                }
                yield s;
            }
            case INTEGER -> bounded("integer", v);
            case NUMBER -> bounded("number", v);
            case DATE -> F.objectNode().put("type", "string").put("pattern", ISO_DATE_PATTERN);
            case CODED -> stringEnum(codes(f));
            case CODED_MULTI -> array(stringEnum(codes(f))).put("minItems", 1);
            case STRING_LIST -> {
                ObjectNode item = F.objectNode().put("type", "string");
                if (v.pattern() != null) {
                    item.put("pattern", v.pattern());
                }
                yield array(item);
            }
        };
    }

    private static ObjectNode bounded(String type, Validation v) {
        ObjectNode s = F.objectNode().put("type", type);
        if (v.min() != null) {
            s.set("minimum", numberNode(v.min()));
        }
        if (v.max() != null) {
            s.set("maximum", numberNode(v.max()));
        }
        return s;
    }

    private static JsonNode numberNode(BigDecimal d) {
        BigDecimal stripped = d.stripTrailingZeros();
        return stripped.scale() <= 0 ? F.numberNode(stripped.toBigIntegerExact()) : F.numberNode(stripped);
    }

    private static List<String> codes(FieldDef f) {
        return f.options().stream().map(OptionDef::code).toList();
    }

    private static ObjectNode documentFlags() {
        return array(stringEnum(DOCUMENT_FLAGS));
    }

    private static ObjectNode quotes() {
        return array(F.objectNode().put("type", "string"))
                .put("description", "Verbatim spans copied from the document, shortest that support the value.");
    }

    private static ObjectNode object() {
        return F.objectNode().put("type", "object");
    }

    private static ObjectNode array(ObjectNode items) {
        ObjectNode a = F.objectNode().put("type", "array");
        a.set("items", items);
        return a;
    }

    private static ObjectNode string(String description) {
        return F.objectNode().put("type", "string").put("description", description);
    }

    private static ObjectNode stringEnum(List<String> values) {
        ObjectNode e = F.objectNode().put("type", "string");
        ArrayNode arr = e.putArray("enum");
        values.forEach(arr::add);
        return e;
    }

    private static void required(ObjectNode o, String... names) {
        ArrayNode r = o.putArray("required");
        for (String n : names) {
            r.add(n);
        }
    }
}
