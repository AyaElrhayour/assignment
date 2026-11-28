package com.caseintake.api;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.regex.Pattern;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ReviewController {
    private static final Pattern SAFE_ID = Pattern.compile("^[A-Za-z0-9_-]+$");

    private final ReviewService reviews;

    public ReviewController(ReviewService reviews) {
        this.reviews = reviews;
    }

    @PatchMapping("/api/documents/{id}/cases/{caseIndex}/fields/{fieldId}")
    public ResponseEntity<JsonNode> review(@PathVariable String id, @PathVariable int caseIndex,
            @PathVariable String fieldId, @RequestBody ReviewRequest request) {
        if (!SAFE_ID.matcher(id).matches() || !SAFE_ID.matcher(fieldId).matches()) {
            throw ApiException.badRequest("Not a document or field id: " + id + ", " + fieldId);
        }
        JsonNode entry = reviews.apply(id, caseIndex, fieldId, request);
        return entry.isNull() ? ResponseEntity.noContent().build() : ResponseEntity.ok(entry);
    }
}
