package com.caseintake.llm;

public class MissingRecordingException extends LlmException {
    private final String documentId;
    private final String stage;

    public MissingRecordingException(String documentId, String stage) {
        super("no recording for " + documentId + " " + stage);
        this.documentId = documentId;
        this.stage = stage;
    }

    public String documentId() {
        return documentId;
    }

    public String stage() {
        return stage;
    }
}
