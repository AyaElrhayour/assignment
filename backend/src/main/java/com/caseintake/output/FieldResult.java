package com.caseintake.output;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.IntNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.LongNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.List;

public record FieldResult(Status status, JsonNode value, Confidence confidence,
                          List<Provenance> provenance, String note) {

    public FieldResult {
        value = normalise(value);
        if (status == null) {
            throw new IllegalArgumentException("status is required");
        }
        if (status == Status.EXTRACTED) {
            if (value == null || confidence == null || provenance == null || provenance.isEmpty()) {
                throw new IllegalArgumentException(
                        "extracted field requires value, confidence and non-empty provenance");
            }
        } else if (value != null || confidence != null) {
            throw new IllegalArgumentException(status + " field must not carry a value or confidence");
        } else if (provenance != null && (status == Status.UNKNOWN || provenance.isEmpty())) {
            throw new IllegalArgumentException("only a conflict may carry provenance, and then at least one quote");
        }
    }

    public static FieldResult extracted(JsonNode value, Confidence confidence,
                                        List<Provenance> provenance, String note) {
        return new FieldResult(Status.EXTRACTED, value, confidence, provenance, note);
    }

    public static FieldResult unknown(String note) {
        return new FieldResult(Status.UNKNOWN, null, null, null, note);
    }

    public static FieldResult conflict(String note) {
        return new FieldResult(Status.CONFLICT, null, null, null, note);
    }

    /** The candidates' quotes, so a reviewer sees each competing value in the text. */
    public static FieldResult conflict(String note, List<Provenance> candidates) {
        return new FieldResult(Status.CONFLICT, null, null, candidates.isEmpty() ? null : candidates, note);
    }

    /** Integral floating point numbers become integers (54, not 54.0), recursively. A top-level null node becomes null. */
    private static JsonNode normalise(JsonNode v) {
        if (v == null || v.isNull() || v.isMissingNode()) {
            return null;
        }
        return normaliseNode(v);
    }

    private static JsonNode normaliseNode(JsonNode v) {
        if (v.isFloatingPointNumber()) {
            double d = v.doubleValue();
            if (!Double.isInfinite(d) && d == Math.rint(d) && Math.abs(d) < 9e18) {
                long l = (long) d;
                return l >= Integer.MIN_VALUE && l <= Integer.MAX_VALUE ? IntNode.valueOf((int) l) : LongNode.valueOf(l);
            }
        } else if (v.isArray()) {
            ArrayNode out = JsonNodeFactory.instance.arrayNode();
            v.forEach(e -> out.add(normaliseNode(e)));
            return out;
        } else if (v.isObject()) {
            ObjectNode out = JsonNodeFactory.instance.objectNode();
            v.fields().forEachRemaining(e -> out.set(e.getKey(), normaliseNode(e.getValue())));
            return out;
        }
        return v;
    }
}
