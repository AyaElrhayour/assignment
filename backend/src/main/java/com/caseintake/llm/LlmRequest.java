package com.caseintake.llm;

/** One model call, recorded under {@code <documentId>/<stage>}: extract, verify, or a duplicate pair. */
public record LlmRequest(String documentId, String stage, String system, String user, ToolSpec tool) {}
