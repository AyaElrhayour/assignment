package com.caseintake.llm;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

class GeminiSchemaTest {
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static JsonNode json(String s) throws Exception {
        return MAPPER.readTree(s.replace('\'', '"'));
    }

    @Test
    void convertsJsonSchemaToTheOpenApiSubset() throws Exception {
        JsonNode in = json("""
                {'type':'object','additionalProperties':false,'required':['b','a'],'properties':{
                  'b':{'type':['string','null'],'description':'reason'},
                  'a':{'type':'array','minItems':1,'items':{'type':'string','enum':['x','y']}},
                  'n':{'type':'integer','minimum':1,'maximum':9},
                  's':{'type':'string','pattern':'^[A-Z]{2}$'}}}""");

        JsonNode out = GeminiSchema.toParameters(in);

        assertThat(out.get("type").asText()).isEqualTo("OBJECT");
        assertThat(out.has("additionalProperties")).isFalse();
        assertThat(out.get("required")).hasSize(2);
        assertThat(out.get("propertyOrdering").toString()).isEqualTo("[\"b\",\"a\",\"n\",\"s\"]");
        assertThat(out.at("/properties/b/type").asText()).isEqualTo("STRING");
        assertThat(out.at("/properties/b/nullable").asBoolean()).isTrue();
        assertThat(out.at("/properties/b/description").asText()).isEqualTo("reason");
        assertThat(out.at("/properties/a/type").asText()).isEqualTo("ARRAY");
        assertThat(out.at("/properties/a/minItems").asText()).isEqualTo("1");
        assertThat(out.at("/properties/a/items/enum").toString()).isEqualTo("[\"x\",\"y\"]");
        assertThat(out.at("/properties/n/type").asText()).isEqualTo("INTEGER");
        assertThat(out.at("/properties/n/minimum").asInt()).isEqualTo(1);
        assertThat(out.at("/properties/s/pattern").asText()).isEqualTo("^[A-Z]{2}$");
    }

    @Test
    void leavesTheInputUntouched() throws Exception {
        JsonNode in = json("{'type':'object','additionalProperties':false,'properties':{}}");

        GeminiSchema.toParameters(in);

        assertThat(in.has("additionalProperties")).isTrue();
        assertThat(in.get("type").asText()).isEqualTo("object");
    }
}
