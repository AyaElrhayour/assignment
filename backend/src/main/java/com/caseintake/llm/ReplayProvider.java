package com.caseintake.llm;

/** Answers from recordings only, keyed by document and stage, so a changed prompt or catalog still replays. */
public final class ReplayProvider implements LlmProvider {
    private final FixtureStore store;

    public ReplayProvider(FixtureStore store) {
        this.store = store;
    }

    @Override
    public LlmResponse complete(LlmRequest request) {
        return store.load(request.documentId(), request.stage())
                .orElseThrow(() -> new MissingRecordingException(request.documentId(), request.stage()));
    }

    @Override
    public String id() {
        return "replay";
    }
}
