package com.caseintake.text;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

class QuoteLocatorTest {
    private static Optional<Span> loc(String text, String quote, OptionalInt near) {
        return new QuoteLocator(new DocumentText(text)).locate(quote, near);
    }

    @Test
    void exactInD01() throws Exception {
        String raw = Files.readString(Path.of("../documents/D01.txt"));
        assertEquals(Optional.of(new Span(276, 284)),
                new QuoteLocator(new DocumentText(raw)).locate("Mrs M.K.", OptionalInt.empty()));
    }

    @Test
    void whitespaceAndCase() {
        DocumentText t = new DocumentText("A 54-year-old woman presented");
        Span s = new QuoteLocator(t).locate("54-YEAR-OLD\n   woman", OptionalInt.empty()).orElseThrow();
        assertEquals("54-year-old woman", t.slice(s));
        DocumentText t2 = new DocumentText("a 54-YEAR-OLD\n   woman");
        Span s2 = new QuoteLocator(t2).locate("54-year-old woman", OptionalInt.empty()).orElseThrow();
        assertEquals("54-YEAR-OLD\n   woman", t2.slice(s2));
    }

    @Test
    void dashAndApostrophe() {
        String text = "it’s 3–4 days";
        DocumentText t = new DocumentText(text);
        Span s = new QuoteLocator(t).locate("it's 3-4 days", OptionalInt.empty()).orElseThrow();
        assertEquals(text, t.slice(s));
    }

    @Test
    void trailingPeriod() {
        DocumentText t = new DocumentText("He recovered and left");
        Span s = new QuoteLocator(t).locate("recovered.", OptionalInt.empty()).orElseThrow();
        assertEquals("recovered", t.slice(s));
        DocumentText t2 = new DocumentText("He recovered. Then");
        assertEquals("recovered", t2.slice(new QuoteLocator(t2).locate("recovered", OptionalInt.empty()).orElseThrow()));
    }

    @Test
    void nearestOccurrence() {
        String text = "aspirin and X and aspirin";
        Span s = loc(text, "aspirin", OptionalInt.of(18)).orElseThrow();
        assertEquals(new Span(18, 25), s);
        assertEquals(new Span(0, 7), loc(text, "aspirin", OptionalInt.empty()).orElseThrow());
        assertEquals(new Span(0, 7), loc(text, "aspirin", OptionalInt.of(2)).orElseThrow());
    }

    @Test
    void nonBmp() {
        DocumentText t = new DocumentText("😀 Age: 54");
        Span s = new QuoteLocator(t).locate("Age: 54", OptionalInt.empty()).orElseThrow();
        assertEquals(new Span(2, 9), s);
        assertEquals("Age: 54", t.slice(s));
        assertEquals(9, t.length());
    }

    @Test
    void notFoundOrTooShort() {
        assertTrue(loc("some text here", "absent phrase", OptionalInt.empty()).isEmpty());
        assertTrue(loc("some text here", "so", OptionalInt.empty()).isEmpty());
        assertTrue(loc("some text here", "  s. ", OptionalInt.empty()).isEmpty());
    }

    @Test
    void spanHelpers() {
        assertThrows(IllegalArgumentException.class, () -> new Span(3, 3));
        assertThrows(IllegalArgumentException.class, () -> new Span(-1, 3));
        assertTrue(new Span(1, 5).overlaps(new Span(4, 8)));
        assertTrue(!new Span(1, 4).overlaps(new Span(4, 8)));
        assertTrue(new Span(2, 3).within(new Span(1, 5)));
    }
}
