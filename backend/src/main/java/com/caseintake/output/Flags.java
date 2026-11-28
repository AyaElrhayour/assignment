package com.caseintake.output;

import java.util.List;
import java.util.Set;

/** Every document-level flag code the pipeline writes; the model may only set the first three. */
public final class Flags {
    public static final String NO_ADVERSE_EVENT = "no_adverse_event";
    public static final String MULTIPLE_PATIENTS = "multiple_patients";
    public static final String POSSIBLE_DUPLICATE = "possible_duplicate";
    public static final String POSSIBLE_PROMPT_INJECTION = "possible_prompt_injection";
    public static final String NO_REPORTABLE_CASE = "no_reportable_case";
    public static final String UNSUPPORTED_FORMAT = "unsupported_format";
    public static final String EXTRACTION_FAILED = "extraction_failed";
    public static final String NO_RECORDING = "no_recording";
    public static final String VERIFICATION_FAILED = "verification_failed";
    /** The schema has no reason field; flags allow free text, so the reviewer sees why there is no case. */
    public static final String NO_CASE_REASON_PREFIX = "no_case_reason: ";

    public static final List<String> MODEL_FLAGS = List.of(NO_ADVERSE_EVENT, MULTIPLE_PATIENTS, POSSIBLE_DUPLICATE);
    public static final Set<String> EXPLAIN_NO_CASE = Set.of(NO_ADVERSE_EVENT, EXTRACTION_FAILED, UNSUPPORTED_FORMAT,
            NO_RECORDING);

    private Flags() {}
}
