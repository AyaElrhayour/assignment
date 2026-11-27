package com.caseintake.extraction;

import static com.caseintake.extraction.ExtractionParser.text;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.List;

public final class VerificationParser {

    private VerificationParser() {}

    public static Verification parse(JsonNode toolInput) {
        ExtractionParser.requireObject(toolInput, ToolSchemaBuilder.VERIFICATION_TOOL);
        List<CaseVerdict> cases = new ArrayList<>();
        for (JsonNode c : ExtractionParser.container(toolInput.get("cases"), JsonNode::isArray, "cases")) {
            JsonNode index = c.get("case_index");
            if (c.isObject() && index != null && index.isIntegralNumber() && index.canConvertToInt()
                    && index.intValue() >= 0) {
                JsonNode fields = c.has("fields")
                        ? ExtractionParser.container(c.get("fields"), JsonNode::isObject, "case fields") : null;
                cases.add(new CaseVerdict(index.intValue(), text(c.get("verdict")), text(c.get("reason")),
                        ExtractionParser.fields(fields, VerificationParser::field)));
            }
        }
        return new Verification(ExtractionParser.documentFlags(toolInput), cases);
    }

    private static FieldVerdict field(JsonNode f) {
        return new FieldVerdict(text(f.get("verdict")), text(f.get("confidence")), ExtractionParser.value(f),
                ExtractionParser.quotes(f), text(f.get("note")));
    }
}
