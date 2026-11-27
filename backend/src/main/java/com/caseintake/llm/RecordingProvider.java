package com.caseintake.llm;

public final class RecordingProvider implements LlmProvider {
    private final LlmProvider delegate;
    private final FixtureStore store;
    private final String promptVersion;

    public RecordingProvider(LlmProvider delegate, FixtureStore store, String promptVersion) {
        this.delegate = delegate;
        this.store = store;
        this.promptVersion = promptVersion;
    }

    @Override
    public LlmResponse complete(LlmRequest request) {
        LlmResponse response;
        try {
            response = delegate.complete(request);
        } catch (LlmException e) {
            store.saveFailure(request, delegate.id(), e.getMessage(), promptVersion);
            throw e;
        }
        store.save(request, response, promptVersion);
        return response;
    }

    @Override
    public String id() {
        return delegate.id();
    }
}
