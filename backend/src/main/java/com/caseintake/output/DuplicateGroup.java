package com.caseintake.output;

import java.util.List;

public record DuplicateGroup(List<String> documentIds, String confidence, String reason) {}
