package com.caseintake.api;

import com.fasterxml.jackson.databind.JsonNode;

public record ReviewRequest(String action, JsonNode value) {

    public boolean hasValue() {
        return value != null && !value.isNull() && !value.isMissingNode();
    }
}
