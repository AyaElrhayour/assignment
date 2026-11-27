package com.caseintake.extraction;

import java.util.List;

public record RawExtraction(List<String> documentFlags, String noCaseReason, List<RawCase> cases) {}
