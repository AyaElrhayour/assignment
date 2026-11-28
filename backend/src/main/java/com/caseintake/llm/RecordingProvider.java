package com.caseintake.llm;

import java.util.HashSet;
import java.util.Set;

public final class RecordingProvider implements LlmProvider {
    private final LlmProvider delegate;
    private final FixtureStore store;
    private final String promptVersion;
    private final Set<String> recordedThisRun = new HashSet<>();

    public RecordingProvider(LlmProvider delegate, FixtureStore store, String promptVersion) {
        this.delegate = delegate;
        this.store = store;
        this.promptVersion = promptVersion;
    }

    @Override
    public LlmResponse complete(LlmRequest request) {
        boolean again = !recordedThisRun.add(request.documentId() + "/" + request.stage());
        LlmResponse response;
        try {
            response = delegate.complete(request);
        } catch (LlmException e) {
            store.saveFailure(request, delegate.id(), e.getMessage(), promptVersion, again);
            throw e;
        }
        store.save(request, response, promptVersion, again);
        return response;
    }

    @Override
    public String id() {
        return delegate.id();
    }
}
