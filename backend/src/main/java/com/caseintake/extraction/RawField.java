package com.caseintake.extraction;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.List;

public record RawField(String status, JsonNode value, String confidence, List<String> quotes, String note) {}
