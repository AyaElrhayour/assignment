package com.caseintake.extraction;

import java.util.List;

public record Verification(List<String> documentFlags, List<CaseVerdict> cases) {}
