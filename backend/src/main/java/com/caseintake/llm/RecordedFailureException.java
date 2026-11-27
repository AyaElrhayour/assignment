package com.caseintake.llm;

/** A failed call replayed from its recording, carrying the provider and model that failed. */
public class RecordedFailureException extends LlmException {
    private final String providerModel;

    public RecordedFailureException(String message, String providerModel) {
        super(message);
        this.providerModel = providerModel;
    }

    public String providerModel() {
        return providerModel;
    }
}
