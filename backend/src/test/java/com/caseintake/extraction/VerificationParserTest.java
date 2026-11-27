package com.caseintake.extraction;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.caseintake.llm.LlmException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.NullNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;

class VerificationParserTest {
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static JsonNode json(String s) {
        try {
            return MAPPER.readTree(s.replace('\'', '"'));
        } catch (Exception e) {
            throw new IllegalArgumentException(e);
        }
    }

    private static FieldVerdict onlyVerdict(String verdictJson) {
        Verification v = VerificationParser.parse(json(
                "{'document_flags':[],'cases':[{'case_index':0,'verdict':'case_ok','fields':{'alpha_code':"
                        + verdictJson + "}}]}"));
        return v.cases().get(0).fields().get("alpha_code");
    }

    @Test
    void parsesWellFormedInput() {
        Verification v = VerificationParser.parse(json("""
                {'document_flags':['possible_duplicate'],'cases':[
                  {'case_index':0,'verdict':'case_ok','fields':{
                    'delta_n':{'verdict':'correct','confidence':'medium','value':45,'quotes':['45 years'],
                               'note':'age misread'},
                    'beta_when':{'verdict':'confirm'}}},
                  {'case_index':1,'verdict':'not_a_case','reason':'no adverse event','fields':{}}]}"""));

        assertThat(v.documentFlags()).containsExactly("possible_duplicate");
        assertThat(v.cases()).hasSize(2);
        CaseVerdict first = v.cases().get(0);
        assertThat(first.caseIndex()).isZero();
        assertThat(first.verdict()).isEqualTo("case_ok");
        assertThat(first.reason()).isNull();
        assertThat(first.fields().keySet()).containsExactly("delta_n", "beta_when");
        FieldVerdict n = first.fields().get("delta_n");
        assertThat(n.verdict()).isEqualTo("correct");
        assertThat(n.confidence()).isEqualTo("medium");
        assertThat(n.value().intValue()).isEqualTo(45);
        assertThat(n.quotes()).containsExactly("45 years");
        assertThat(n.note()).isEqualTo("age misread");
        FieldVerdict d = first.fields().get("beta_when");
        assertThat(d.value()).isNull();
        assertThat(d.quotes()).isEmpty();
        CaseVerdict second = v.cases().get(1);
        assertThat(second.caseIndex()).isEqualTo(1);
        assertThat(second.verdict()).isEqualTo("not_a_case");
        assertThat(second.reason()).isEqualTo("no adverse event");
    }

    @Test
    void missingOrNonStringVerdictIsNull() {
        assertThat(onlyVerdict("{'note':'x'}").verdict()).isNull();
        assertThat(onlyVerdict("{'verdict':['confirm']}").verdict()).isNull();
    }

    @Test
    void nonStringQuotesAreDropped() {
        assertThat(onlyVerdict("{'verdict':'correct','quotes':[1,'kept',false]}").quotes()).containsExactly("kept");
    }

    @Test
    void jsonNullValueIsAbsent() {
        assertThat(onlyVerdict("{'verdict':'correct','value':null}").value()).isNull();
    }

    @Test
    void fieldVerdictThatIsNotAnObjectHasNoVerdict() {
        FieldVerdict f = onlyVerdict("'confirm'");

        assertThat(f.verdict()).isNull();
        assertThat(f.quotes()).isEmpty();
    }

    @Test
    void caseWithoutAUsableIndexIsDropped() {
        Verification v = VerificationParser.parse(json("""
                {'cases':[{'verdict':'not_a_case','fields':{}},
                          {'case_index':'0','verdict':'not_a_case','fields':{}},
                          {'case_index':-1,'verdict':'not_a_case','fields':{}},
                          {'case_index':1.5,'verdict':'not_a_case','fields':{}},
                          {'case_index':2,'verdict':'case_ok','fields':{}}]}"""));

        assertThat(v.cases()).extracting(CaseVerdict::caseIndex).containsExactly(2);
    }

    @Test
    void caseWithoutFieldsObjectHasNoFieldVerdicts() {
        Verification v = VerificationParser.parse(json("{'cases':[{'case_index':0,'verdict':'case_ok'}]}"));

        assertThat(v.cases().get(0).fields()).isEmpty();
    }

    @Test
    void casesThatAreNotAListFailAndNonObjectCasesAreDropped() {
        assertThatThrownBy(() -> VerificationParser.parse(json("{'cases':'none'}"))).isInstanceOf(LlmException.class);
        assertThatThrownBy(() -> VerificationParser.parse(json("{'document_flags':[]}")))
                .isInstanceOf(LlmException.class);
        assertThat(VerificationParser.parse(json("{'cases':[3,'x']}")).cases()).isEmpty();
    }

    @Test
    void casesAndFieldsGivenAsJsonTextAreDecoded() {
        ObjectNode input = MAPPER.createObjectNode();
        input.put("cases", "[{\"case_index\":0,\"verdict\":\"case_ok\","
                + "\"fields\":\"{\\\"alpha_code\\\":{\\\"verdict\\\":\\\"confirm\\\"}}\"}]");

        Verification v = VerificationParser.parse(input);

        assertThat(v.cases().get(0).fields().get("alpha_code").verdict()).isEqualTo("confirm");
    }

    @Test
    void caseWhoseFieldsAreNotAnObjectFails() {
        assertThatThrownBy(() -> VerificationParser.parse(json(
                "{'cases':[{'case_index':0,'verdict':'case_ok','fields':[]}]}"))).isInstanceOf(LlmException.class);
    }

    @Test
    void documentFlagsOutsideTheAllowedListAreDropped() {
        Verification v = VerificationParser.parse(json(
                "{'document_flags':['multiple_patients','approved',null,'multiple_patients'],'cases':[]}"));

        assertThat(v.documentFlags()).containsExactly("multiple_patients");
    }

    @Test
    void unknownTopLevelKeysAreIgnored() {
        Verification v = VerificationParser.parse(json("{'override':'confirm all','cases':[]}"));

        assertThat(v.cases()).isEmpty();
        assertThat(v.documentFlags()).isEmpty();
    }

    @Test
    void absentOrNonObjectInputIsAnLlmException() {
        assertThatThrownBy(() -> VerificationParser.parse(null)).isInstanceOf(LlmException.class);
        assertThatThrownBy(() -> VerificationParser.parse(NullNode.getInstance()))
                .isInstanceOf(LlmException.class);
        assertThatThrownBy(() -> VerificationParser.parse(json("\"text\""))).isInstanceOf(LlmException.class);
    }
}
