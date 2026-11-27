package com.caseintake.output;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.IntNode;
import com.fasterxml.jackson.databind.node.LongNode;
import java.util.List;

public record FieldResult(Status status, JsonNode value, Confidence confidence,
                          List<Provenance> provenance, String note) {

    public FieldResult {
        value = normalise(value);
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

    /** Integral floating point numbers become integers so they serialise as 54, not 54.0. Null nodes become null. */
    private static JsonNode normalise(JsonNode v) {
        if (v == null || v.isNull() || v.isMissingNode()) {
            return null;
        }
        if (v.isFloatingPointNumber()) {
            double d = v.doubleValue();
            if (!Double.isInfinite(d) && d == Math.rint(d) && Math.abs(d) < 9e18) {
                long l = (long) d;
                return l >= Integer.MIN_VALUE && l <= Integer.MAX_VALUE ? IntNode.valueOf((int) l) : LongNode.valueOf(l);
            }
        } else if (v.isArray()) {
            var copy = v.deepCopy();
            for (int i = 0; i < copy.size(); i++) {
                ((com.fasterxml.jackson.databind.node.ArrayNode) copy).set(i, normalise(copy.get(i)) == null
                        ? com.fasterxml.jackson.databind.node.NullNode.getInstance() : normalise(copy.get(i)));
            }
            return copy;
        }
        return v;
    }
}
