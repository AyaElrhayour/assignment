package com.caseintake.extraction;

import static org.assertj.core.api.Assertions.assertThat;

import com.caseintake.catalog.FieldType;
import com.fasterxml.jackson.databind.node.DecimalNode;
import com.fasterxml.jackson.databind.node.IntNode;
import com.fasterxml.jackson.databind.node.TextNode;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

class StatedValueTest {

    private static boolean integer(int v, String... quotes) {
        return StatedValue.isStated(FieldType.INTEGER, IntNode.valueOf(v), List.of(quotes));
    }

    private static boolean number(String v, String... quotes) {
        return StatedValue.isStated(FieldType.NUMBER, new DecimalNode(new BigDecimal(v)), List.of(quotes));
    }

    private static boolean date(String v, String... quotes) {
        return StatedValue.isStated(FieldType.DATE, TextNode.valueOf(v), List.of(quotes));
    }

    @Test
    void integerWrittenInTheQuoteIsStated() {
        assertThat(integer(54, "54-year-old")).isTrue();
        assertThat(integer(1000, "1,000 mg")).isTrue();
    }

    @Test
    void integerComputedFromTheQuoteIsNotStated() {
        assertThat(integer(81, "born 1944")).isFalse();
        assertThat(integer(54, "fifty-four years old")).isFalse();
        assertThat(integer(5, "54-year-old")).isFalse();
    }

    @Test
    void numberIgnoresFormatting() {
        assertThat(number("0.25", "0.25 mg")).isTrue();
        assertThat(number("0.5", "0,5 mg")).isTrue();
        assertThat(number("2", "2.0 mg")).isTrue();
        assertThat(number("2.5", "25 mg")).isFalse();
    }

    @Test
    void partOfADecimalIsNotTheNumber() {
        assertThat(integer(5, "2.5 mg")).isFalse();
        assertThat(integer(2, "2.5 mg")).isFalse();
    }

    @Test
    void dottedDateTokenIsNotANumber() {
        assertThat(integer(24, "2.3.24")).isFalse();
    }

    @Test
    void numberInAnyQuoteCounts() {
        assertThat(number("40", "dose was", "40 mg daily")).isTrue();
    }

    @Test
    void dateWithDayMonthAndYearWrittenIsStated() {
        assertThat(date("2024-03-02", "2 March 2024")).isTrue();
        assertThat(date("2024-03-02", "02/03/2024")).isTrue();
        assertThat(date("2024-03-02", "Mar 2nd, 2024")).isTrue();
        assertThat(date("2024-03-02", "2.3.24")).isTrue();
    }

    @Test
    void dateWithMissingPartsIsNotStated() {
        assertThat(date("2024-03-12", "about a week and a half in")).isFalse();
        assertThat(date("2024-03-02", "March 2024")).isFalse();
        assertThat(date("2024-03-02", "2 March")).isFalse();
        assertThat(date("2024-03-02", "2 April 2024")).isFalse();
    }

    @Test
    void datePartsMaySpreadOverQuotes() {
        assertThat(date("2024-03-02", "on 2 March", "in 2024")).isTrue();
    }

    @Test
    void unparseableDateIsNotStated() {
        assertThat(date("2024-02-31", "31 February 2024")).isFalse();
    }

    @Test
    void otherTypesAreAlwaysStated() {
        assertThat(StatedValue.isStated(FieldType.CODED, TextNode.valueOf("x"), List.of("nothing"))).isTrue();
        assertThat(StatedValue.isStated(FieldType.STRING, TextNode.valueOf("x"), List.of("nothing"))).isTrue();
    }
}
