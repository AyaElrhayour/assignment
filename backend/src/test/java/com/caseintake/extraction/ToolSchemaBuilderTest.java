package com.caseintake.extraction;

import static org.assertj.core.api.Assertions.assertThat;

import com.caseintake.catalog.FieldDef;
import com.caseintake.catalog.FieldType;
import com.caseintake.catalog.Validation;
import com.caseintake.llm.ToolSpec;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class ToolSchemaBuilderTest {

    private static List<String> names(JsonNode objectNode) {
        List<String> out = new ArrayList<>();
        objectNode.fieldNames().forEachRemaining(out::add);
        return out;
    }

    private static List<String> texts(JsonNode array) {
        List<String> out = new ArrayList<>();
        array.forEach(n -> out.add(n.asText()));
        return out;
    }

    private static JsonNode extractionFields(ToolSpec spec) {
        return spec.inputSchema().at("/properties/cases/items/properties/fields");
    }

    private static JsonNode verificationFields(ToolSpec spec) {
        return spec.inputSchema().at("/properties/cases/items/properties/fields");
    }

    @Test
    void extractionToolIsNamedAndHasOneRequiredPropertyPerCatalogField() {
        ToolSpec spec = ToolSchemaBuilder.extraction(TestCatalogs.base());

        assertThat(spec.name()).isEqualTo("record_extraction");
        assertThat(spec.description()).isNotBlank();
        JsonNode fields = extractionFields(spec);
        List<String> ids = List.of("alpha_code", "beta_when", "gamma_tags", "delta_n", "epsilon_set", "zeta_text",
                "eta_amount");
        assertThat(names(fields.get("properties"))).containsExactlyElementsOf(ids);
        assertThat(texts(fields.get("required"))).containsExactlyElementsOf(ids);
        assertThat(fields.get("additionalProperties").asBoolean()).isFalse();
    }

    @Test
    void extractionFieldObjectRequiresStatusAndQuotesOnly() {
        JsonNode field = extractionFields(ToolSchemaBuilder.extraction(TestCatalogs.base())).at("/properties/alpha_code");

        assertThat(texts(field.get("required"))).containsExactly("status", "quotes");
        assertThat(texts(field.at("/properties/status/enum"))).containsExactly("extracted", "unknown", "conflict");
        assertThat(texts(field.at("/properties/confidence/enum"))).containsExactly("high", "medium", "low");
        assertThat(field.at("/properties/quotes/type").asText()).isEqualTo("array");
        assertThat(field.at("/properties/quotes/items/type").asText()).isEqualTo("string");
        assertThat(field.at("/properties/note/type").asText()).isEqualTo("string");
    }

    @Test
    void listItemsCarryTheCatalogPattern() {
        FieldDef tags = new FieldDef("kappa_tags", "Kappa tags", "first", FieldType.STRING_LIST, List.of(),
                new Validation("^[a-z ]+$", null, null), null);

        JsonNode schema = ToolSchemaBuilder.valueSchema(tags);

        assertThat(schema.at("/items/pattern").asText()).isEqualTo("^[a-z ]+$");
        assertThat(ToolSchemaBuilder.valueSchema(TestCatalogs.base().field("gamma_tags").orElseThrow())
                .at("/items").has("pattern")).isFalse();
    }

    @Test
    void valueSchemasFollowTheCatalogTypeAndValidation() {
        JsonNode p = extractionFields(ToolSchemaBuilder.extraction(TestCatalogs.base())).get("properties");

        JsonNode coded = p.at("/alpha_code/properties/value");
        assertThat(coded.get("type").asText()).isEqualTo("string");
        assertThat(texts(coded.get("enum"))).containsExactly("a_one", "a_two");

        JsonNode date = p.at("/beta_when/properties/value");
        assertThat(date.get("type").asText()).isEqualTo("string");
        assertThat(date.get("pattern").asText()).isEqualTo("^\\d{4}-\\d{2}-\\d{2}$");

        JsonNode list = p.at("/gamma_tags/properties/value");
        assertThat(list.get("type").asText()).isEqualTo("array");
        assertThat(list.at("/items/type").asText()).isEqualTo("string");

        JsonNode integer = p.at("/delta_n/properties/value");
        assertThat(integer.get("type").asText()).isEqualTo("integer");
        assertThat(integer.get("minimum").isIntegralNumber()).isTrue();
        assertThat(integer.get("minimum").asInt()).isEqualTo(1);
        assertThat(integer.get("maximum").asInt()).isEqualTo(9);

        JsonNode multi = p.at("/epsilon_set/properties/value");
        assertThat(multi.get("type").asText()).isEqualTo("array");
        assertThat(multi.get("minItems").asInt()).isEqualTo(1);
        assertThat(texts(multi.at("/items/enum"))).containsExactly("e_x", "e_y");

        JsonNode string = p.at("/zeta_text/properties/value");
        assertThat(string.get("type").asText()).isEqualTo("string");
        assertThat(string.get("pattern").asText()).isEqualTo("^[A-Z]{2}$");

        JsonNode number = p.at("/eta_amount/properties/value");
        assertThat(number.get("type").asText()).isEqualTo("number");
        assertThat(number.get("minimum").decimalValue()).isEqualByComparingTo("0.5");
        assertThat(number.has("maximum")).isFalse();
    }

    @Test
    void extractionTopLevelHasDocumentFlagsReasonAndCases() {
        JsonNode schema = ToolSchemaBuilder.extraction(TestCatalogs.base()).inputSchema();

        assertThat(schema.get("type").asText()).isEqualTo("object");
        assertThat(texts(schema.at("/properties/document_flags/items/enum")))
                .containsExactly("no_adverse_event", "multiple_patients", "possible_duplicate");
        assertThat(texts(schema.at("/properties/no_case_reason/type"))).containsExactly("string", "null");
        assertThat(schema.at("/properties/cases/items/properties/label/type").asText()).isEqualTo("string");
        assertThat(texts(schema.at("/properties/cases/items/required"))).containsExactly("label", "fields");
        assertThat(texts(schema.get("required"))).containsExactly("document_flags", "no_case_reason", "cases");
    }

    @Test
    void verificationToolHasVerdictEnumsPerFieldAndPerCase() {
        ToolSpec spec = ToolSchemaBuilder.verification(TestCatalogs.base());

        assertThat(spec.name()).isEqualTo("record_verification");
        assertThat(spec.description()).isNotBlank();
        JsonNode schema = spec.inputSchema();
        JsonNode caseItem = schema.at("/properties/cases/items");
        assertThat(texts(caseItem.at("/properties/verdict/enum"))).containsExactly("case_ok", "not_a_case");
        assertThat(caseItem.at("/properties/case_index/type").asText()).isEqualTo("integer");
        assertThat(caseItem.at("/properties/reason/type").asText()).isEqualTo("string");
        assertThat(texts(caseItem.get("required"))).containsExactly("case_index", "verdict", "fields");
        assertThat(texts(schema.at("/properties/document_flags/items/enum")))
                .containsExactly("no_adverse_event", "multiple_patients", "possible_duplicate");

        JsonNode fields = verificationFields(spec);
        assertThat(names(fields.get("properties"))).containsExactly("alpha_code", "beta_when", "gamma_tags",
                "delta_n", "epsilon_set", "zeta_text", "eta_amount");
        assertThat(texts(fields.get("required"))).hasSize(7);
        JsonNode verdict = fields.at("/properties/delta_n");
        assertThat(texts(verdict.at("/properties/verdict/enum")))
                .containsExactly("confirm", "lower_confidence", "to_unknown", "to_conflict", "correct");
        assertThat(texts(verdict.get("required"))).containsExactly("verdict");
        assertThat(texts(verdict.at("/properties/confidence/enum"))).containsExactly("high", "medium", "low");
        assertThat(verdict.at("/properties/value/type").asText()).isEqualTo("integer");
        assertThat(verdict.at("/properties/value/maximum").asInt()).isEqualTo(9);
        assertThat(verdict.at("/properties/quotes/items/type").asText()).isEqualTo("string");
        assertThat(verdict.at("/properties/note/type").asText()).isEqualTo("string");
    }

    @Test
    void addingAFieldToTheCatalogAddsItToBothSchemas() {
        var catalog = TestCatalogs.withExtraField();

        JsonNode extraction = extractionFields(ToolSchemaBuilder.extraction(catalog));
        JsonNode verification = verificationFields(ToolSchemaBuilder.verification(catalog));

        assertThat(names(extraction.get("properties"))).endsWith("omega_new");
        assertThat(texts(extraction.get("required"))).endsWith("omega_new");
        assertThat(texts(extraction.at("/properties/omega_new/properties/value/enum"))).containsExactly("o_yes", "o_no");
        assertThat(names(verification.get("properties"))).endsWith("omega_new");
        assertThat(texts(verification.at("/properties/omega_new/properties/value/enum")))
                .containsExactly("o_yes", "o_no");
    }
}
