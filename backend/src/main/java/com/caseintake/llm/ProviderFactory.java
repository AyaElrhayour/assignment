package com.caseintake.llm;

import java.nio.file.Path;
import java.util.Map;

public final class ProviderFactory {
    public enum Mode { LIVE, REPLAY }

    private ProviderFactory() {}

    public static LlmProvider create(LlmProperties p, Mode mode, Path fixtures, String promptVersion) {
        return create(p, mode, fixtures, promptVersion, System.getenv());
    }

    static LlmProvider create(LlmProperties p, Mode mode, Path fixtures, String promptVersion,
            Map<String, String> env) {
        FixtureStore store = new FixtureStore(fixtures);
        if (mode == Mode.REPLAY) {
            return new ReplayProvider(store);
        }
        LlmProvider live = switch (p.provider()) {
            case "anthropic" -> AnthropicProvider.create(p, env.get(AnthropicProvider.KEY_VARIABLE));
            case "gemini" -> GeminiProvider.create(p, env.get(GeminiProvider.KEY_VARIABLE));
            default -> throw new LlmException("unknown LLM provider: " + p.provider());
        };
        return new RecordingProvider(live, store, promptVersion);
    }
}
