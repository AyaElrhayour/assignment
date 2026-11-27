package com.caseintake.extraction;

import java.util.Map;

public record CaseVerdict(int caseIndex, String verdict, String reason, Map<String, FieldVerdict> fields) {}
