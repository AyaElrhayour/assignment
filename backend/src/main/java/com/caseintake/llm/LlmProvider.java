package com.caseintake.llm;

public interface LlmProvider {
    LlmResponse complete(LlmRequest request);

    String id();
}
