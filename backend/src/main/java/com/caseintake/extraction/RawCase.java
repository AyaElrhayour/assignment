package com.caseintake.extraction;

import java.util.LinkedHashMap;

public record RawCase(String label, LinkedHashMap<String, RawField> fields) {}
