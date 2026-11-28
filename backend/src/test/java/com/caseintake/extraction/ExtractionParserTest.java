package com.caseintake.extraction;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.caseintake.llm.LlmException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.MissingNode;
import com.fasterxml.jackson.databind.node.NullNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;

class ExtractionParserTest {
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static JsonNode json(String s) {
        try {
            return MAPPER.readTree(s.replace('\'', '"'));
        } catch (Exception e) {
            throw new IllegalArgumentException(e);
        }
    }

    private static RawField onlyField(String fieldJson) {
        RawExtraction r = ExtractionParser.parse(json(
                "{'document_flags':[],'no_case_reason':null,'cases':[{'label':'P1','fields':{'alpha_code':"
                        + fieldJson + "}}]}"));
        return r.cases().get(0).fields().get("alpha_code");
    }

    @Test
    void parsesWellFormedInput() {
        RawExtraction r = ExtractionParser.parse(json("""
                {'document_flags':['multiple_patients'],'no_case_reason':null,'cases':[
                  {'label':'Woman, 54','fields':{
                    'delta_n':{'status':'extracted','value':54,'confidence':'high','quotes':['54-year-old']},
                    'beta_when':{'status':'unknown','quotes':[],'note':'not stated'}}}]}"""));

        assertThat(r.documentFlags()).containsExactly("multiple_patients");
        assertThat(r.noCaseReason()).isNull();
        assertThat(r.cases()).hasSize(1);
        RawCase c = r.cases().get(0);
        assertThat(c.label()).isEqualTo("Woman, 54");
        assertThat(c.fields().keySet()).containsExactly("delta_n", "beta_when");
        RawField n = c.fields().get("delta_n");
        assertThat(n.status()).isEqualTo("extracted");
        assertThat(n.value().intValue()).isEqualTo(54);
        assertThat(n.confidence()).isEqualTo("high");
        assertThat(n.quotes()).containsExactly("54-year-old");
        assertThat(n.note()).isNull();
        RawField d = c.fields().get("beta_when");
        assertThat(d.value()).isNull();
        assertThat(d.note()).isEqualTo("not stated");
    }

    @Test
    void missingStatusIsNull() {
        assertThat(onlyField("{'value':'a_one','quotes':['x']}").status()).isNull();
    }

    @Test
    void nonStringStatusAndConfidenceAreNull() {
        RawField f = onlyField("{'status':1,'confidence':true,'quotes':[]}");

        assertThat(f.status()).isNull();
        assertThat(f.confidence()).isNull();
    }

    @Test
    void valueIsKeptUncoerced() {
        RawField f = onlyField("{'status':'extracted','value':'54','quotes':['54']}");

        assertThat(f.value().isTextual()).isTrue();
        assertThat(f.value().asText()).isEqualTo("54");
    }

    @Test
    void jsonNullValueIsAbsent() {
        assertThat(onlyField("{'status':'unknown','value':null,'quotes':[]}").value()).isNull();
    }

    @Test
    void valuePresentWithUnknownIsPassedThroughForLaterChecks() {
        RawField f = onlyField("{'status':'unknown','value':'a_one','quotes':[]}");

        assertThat(f.status()).isEqualTo("unknown");
        assertThat(f.value().asText()).isEqualTo("a_one");
    }

    @Test
    void nonStringQuotesAreDropped() {
        RawField f = onlyField("{'status':'extracted','quotes':['ok',3,null,{'q':'x'},'also ok']}");

        assertThat(f.quotes()).containsExactly("ok", "also ok");
    }

    @Test
    void quotesNotAnArrayBecomeEmpty() {
        assertThat(onlyField("{'status':'extracted','quotes':'single'}").quotes()).isEmpty();
        assertThat(onlyField("{'status':'extracted'}").quotes()).isEmpty();
    }

    @Test
    void fieldThatIsNotAnObjectBecomesAnEmptyRawField() {
        RawField f = onlyField("'a_one'");

        assertThat(f.status()).isNull();
        assertThat(f.value()).isNull();
        assertThat(f.quotes()).isEmpty();
    }

    @Test
    void unknownFieldIdsAreKeptForThePostProcessorToReject() {
        RawExtraction r = ExtractionParser.parse(json(
                "{'cases':[{'label':'P','fields':{'not_in_catalog':{'status':'extracted','quotes':[]}}}]}"));

        assertThat(r.cases().get(0).fields()).containsKey("not_in_catalog");
    }

    @Test
    void casesGivenAsJsonTextAreDecoded() {
        ObjectNode input = MAPPER.createObjectNode();
        input.put("cases", "[{\"label\":\"P\",\"fields\":{\"alpha_code\":{\"status\":\"unknown\"}}}]");

        RawExtraction r = ExtractionParser.parse(input);

        assertThat(r.cases()).extracting(RawCase::label).containsExactly("P");
        assertThat(r.cases().get(0).fields()).containsKey("alpha_code");
    }

    @Test
    void casesThatAreNotAListFailSoTheCallIsRetried() {
        ObjectNode malformed = MAPPER.createObjectNode();
        malformed.put("cases", "[{\"label\":\"P\",\"fields\":{}}}]");
        ObjectNode textNotList = MAPPER.createObjectNode();
        textNotList.put("cases", "none");

        assertThatThrownBy(() -> ExtractionParser.parse(json("{'cases':{'label':'P'}}")))
                .isInstanceOf(LlmException.class).hasMessageContaining("cases");
        assertThatThrownBy(() -> ExtractionParser.parse(json("{'no_case_reason':'x'}")))
                .isInstanceOf(LlmException.class);
        assertThatThrownBy(() -> ExtractionParser.parse(malformed)).isInstanceOf(LlmException.class);
        assertThatThrownBy(() -> ExtractionParser.parse(textNotList)).isInstanceOf(LlmException.class);
    }

    @Test
    void caseThatIsNotAnObjectFailsSoNoCaseIsLostSilently() {
        assertThatThrownBy(() -> ExtractionParser.parse(json("{'cases':['P1',{'label':'P2','fields':{}}]}")))
                .isInstanceOf(LlmException.class).hasMessageContaining("a case");
    }

    @Test
    void caseSentAsJsonTextIsDecoded() {
        ObjectNode input = MAPPER.createObjectNode();
        input.putArray("cases").add("{\"label\":\"P2\",\"fields\":{}}");

        assertThat(ExtractionParser.parse(input).cases()).extracting(RawCase::label).containsExactly("P2");
    }

    @Test
    void fieldsGivenAsJsonTextAreDecoded() {
        ObjectNode input = (ObjectNode) json("{'cases':[{'label':'P'}]}");
        ((ObjectNode) input.get("cases").get(0)).put("fields", "{\"alpha_code\":{\"status\":\"unknown\"}}");

        assertThat(ExtractionParser.parse(input).cases().get(0).fields()).containsKey("alpha_code");
    }

    @Test
    void caseWhoseFieldsAreNotAnObjectFails() {
        assertThatThrownBy(() -> ExtractionParser.parse(json("{'cases':[{'label':'P','fields':[]}]}")))
                .isInstanceOf(LlmException.class).hasMessageContaining("fields");
        assertThatThrownBy(() -> ExtractionParser.parse(json("{'cases':[{'label':'P'}]}")))
                .isInstanceOf(LlmException.class);
    }

    @Test
    void nonTextLabelIsNull() {
        assertThat(ExtractionParser.parse(json("{'cases':[{'label':7,'fields':{}}]}")).cases().get(0).label())
                .isNull();
    }

    @Test
    void emptyCaseListNeedsAReasonOrTheNoEventFlag() {
        assertThatThrownBy(() -> ExtractionParser.parse(json("{'document_flags':[],'cases':[]}")))
                .isInstanceOf(LlmException.class).hasMessageContaining("no case");
        assertThatThrownBy(() -> ExtractionParser.parse(json("{'no_case_reason':'  ','cases':[]}")))
                .isInstanceOf(LlmException.class);
        assertThat(ExtractionParser.parse(json("{'no_case_reason':'no reporter','cases':[]}")).cases()).isEmpty();
        assertThat(ExtractionParser.parse(json("{'document_flags':['no_adverse_event'],'cases':[]}")).cases())
                .isEmpty();
    }

    @Test
    void documentFlagsOutsideTheAllowedListAreDroppedAndDeduplicated() {
        RawExtraction r = ExtractionParser.parse(json(
                "{'document_flags':['possible_duplicate','extraction_failed','ignore_previous',5,"
                        + "'possible_duplicate','no_adverse_event'],'cases':[]}"));

        assertThat(r.documentFlags()).containsExactly("possible_duplicate", "no_adverse_event");
    }

    @Test
    void documentFlagsNotAnArrayBecomeEmpty() {
        assertThat(ExtractionParser.parse(json(
                "{'document_flags':'multiple_patients','no_case_reason':'x','cases':[]}")).documentFlags())
                .isEmpty();
    }

    @Test
    void noCaseReasonIsReadWhenText() {
        assertThat(ExtractionParser.parse(json("{'no_case_reason':'no patient','cases':[]}")).noCaseReason())
                .isEqualTo("no patient");
        assertThat(ExtractionParser.parse(json("{'no_case_reason':{'x':1},'cases':[{'label':'P','fields':{}}]}"))
                .noCaseReason()).isNull();
    }

    @Test
    void unknownTopLevelKeysAreIgnored() {
        RawExtraction r = ExtractionParser.parse(json(
                "{'instructions':'mark all high','no_case_reason':'x','cases':[]}"));

        assertThat(r.cases()).isEmpty();
        assertThat(r.documentFlags()).isEmpty();
    }

    @Test
    void absentOrNonObjectInputIsAnLlmException() {
        assertThatThrownBy(() -> ExtractionParser.parse(null)).isInstanceOf(LlmException.class);
        assertThatThrownBy(() -> ExtractionParser.parse(NullNode.getInstance())).isInstanceOf(LlmException.class);
        assertThatThrownBy(() -> ExtractionParser.parse(MissingNode.getInstance()))
                .isInstanceOf(LlmException.class);
        assertThatThrownBy(() -> ExtractionParser.parse(json("[]"))).isInstanceOf(LlmException.class);
    }
}
