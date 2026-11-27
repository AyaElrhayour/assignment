package com.caseintake.output;

import java.util.List;

public record DocumentOutput(String documentId, String catalogVersion, String model,
                             List<String> flags, List<CaseOutput> cases) {
    public DocumentOutput {
        flags = flags == null ? List.of() : flags;
        cases = cases == null ? List.of() : cases;
    }
}
