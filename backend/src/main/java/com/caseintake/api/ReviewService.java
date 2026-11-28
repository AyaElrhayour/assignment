package com.caseintake.api;

import com.caseintake.catalog.Catalog;
import com.caseintake.catalog.FieldDef;
import com.caseintake.catalog.ValueValidator;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.NullNode;
import java.util.Optional;
import org.springframework.stereotype.Service;

@Service
public class ReviewService {
    private final Catalog catalog;
    private final DocumentRepository documents;
    private final ReviewStore store;

    public ReviewService(Catalog catalog, DocumentRepository documents, ReviewStore store) {
        this.catalog = catalog;
        this.documents = documents;
        this.store = store;
    }

    /** Returns the stored entry, or a JSON null after {@code clear}. */
    public JsonNode apply(String docId, int caseIndex, String fieldId, ReviewRequest request) {
        DocumentDetail doc = documents.find(docId).orElseThrow(() -> ApiException.notFound("No document " + docId));
        boolean caseExists = false;
        for (JsonNode c : doc.extraction().path("cases")) {
            caseExists |= c.path("case_index").asInt(-1) == caseIndex;
        }
        if (!caseExists) {
            throw ApiException.notFound("Document " + docId + " has no case " + caseIndex);
        }
        FieldDef field = catalog.field(fieldId)
                .orElseThrow(() -> ApiException.notFound("No field " + fieldId + " in the catalog"));
        String action = request.action() == null ? "" : request.action();
        switch (action) {
            case "accept", "reject" -> {
                if (request.hasValue()) {
                    throw ApiException.badRequest("Only an edit carries a value");
                }
                return store.set(docId, caseIndex, fieldId, action, null);
            }
            case "edit" -> {
                if (!request.hasValue()) {
                    throw ApiException.badRequest("An edit needs a value");
                }
                Optional<String> invalid = ValueValidator.validate(field, request.value());
                if (invalid.isPresent()) {
                    throw ApiException.badRequest("Value " + request.value() + " is not valid for " + field.label()
                            + ": " + invalid.get());
                }
                return store.set(docId, caseIndex, fieldId, action, request.value());
            }
            case "clear" -> {
                store.clear(docId, caseIndex, fieldId);
                return NullNode.getInstance();
            }
            default -> throw ApiException.badRequest("Action must be accept, reject, edit or clear, not '" + action
                    + "'");
        }
    }
}
