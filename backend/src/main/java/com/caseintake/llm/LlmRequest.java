package com.caseintake.llm;

/** One model call: {@code stage} is {@code extract} or {@code verify}. */
public record LlmRequest(String documentId, String stage, String system, String user, ToolSpec tool) {}
