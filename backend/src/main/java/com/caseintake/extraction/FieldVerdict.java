package com.caseintake.extraction;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.List;

public record FieldVerdict(String verdict, String confidence, JsonNode value, List<String> quotes, String note) {}
