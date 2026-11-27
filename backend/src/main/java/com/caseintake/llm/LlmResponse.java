package com.caseintake.llm;

import com.fasterxml.jackson.databind.JsonNode;

public record LlmResponse(String providerModel, JsonNode toolInput, JsonNode rawRequest, JsonNode rawResponse,
                          int attempts) {}
