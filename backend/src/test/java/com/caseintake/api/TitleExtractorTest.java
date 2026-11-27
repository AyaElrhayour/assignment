package com.caseintake.api;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class TitleExtractorTest {

    @Test
    void emailUsesItsSubject() {
        assertThat(TitleExtractor.title("""
                From: someone@example.test
                To: safety@example.test
                Subject:   Side effects from a tablet\s
                Date: 3 March 2026

                Hello,
                """)).isEqualTo("Side effects from a tablet");
    }

    @Test
    void letterUsesItsReLine() {
        assertThat(TitleExtractor.title("""
                Some Clinic
                Somewhere
                Date: 10 March 2026
                To: Drug Safety
                Re: Suspected adverse drug reaction
                Dear Colleague,
                """)).isEqualTo("Suspected adverse drug reaction");
    }

    @Test
    void subjectWinsOverRe() {
        assertThat(TitleExtractor.title("Re: second\nSubject: first\n")).isEqualTo("first");
    }

    @Test
    void reportUsesItsFirstCapitalisedHeadingWithoutPageMarks() {
        assertThat(TitleExtractor.title("""
                Northbank Service
                Some Clinic

                ADVERSE DRUG REACTION REPORT                                    Page 1 of 3
                Report date: 11 April 2026
                PATIENT
                """)).isEqualTo("ADVERSE DRUG REACTION REPORT");
    }

    @Test
    void singleCapitalisedWordIsNotAHeading() {
        assertThat(TitleExtractor.title("Suspected reaction report - nurse\nPATIENT\nAge: 45\n"))
                .isEqualTo("Suspected reaction report - nurse");
    }

    @Test
    void sectionHeadingsDeepInTheBodyAreNotTitles() {
        assertThat(TitleExtractor.title("""
                Suspected reaction report - nurse
                Some Practice
                Some Town
                Report completed: 15/05/2026
                Reporter: A Nurse
                Initials: withheld
                Age: 45
                Sex: Female

                SUSPECT MEDICINE
                """)).isEqualTo("Suspected reaction report - nurse");
    }

    @Test
    void otherwiseFirstLineThatIsNotAHeaderOrDate() {
        assertThat(TitleExtractor.title("""

                Date: 21 May 2026
                To: Pharmacovigilance
                24 February 2026
                Clinica Example
                Valencia
                """)).isEqualTo("Clinica Example");
    }

    @Test
    void longTitlesAreShortened() {
        String t = TitleExtractor.title("Subject: " + "word ".repeat(60));

        assertThat(t).hasSizeLessThanOrEqualTo(120).endsWith("…");
    }

    @Test
    void emptyTextHasNoTitle() {
        assertThat(TitleExtractor.title("")).isNull();
        assertThat(TitleExtractor.title("\n  \n")).isNull();
        assertThat(TitleExtractor.title(null)).isNull();
    }
}
