package com.caseintake.api;

import java.util.List;
import java.util.regex.Pattern;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/documents")
public class DocumentController {
    private static final Pattern SAFE_ID = Pattern.compile("^[A-Za-z0-9_-]+$");

    private final DocumentRepository repository;

    public DocumentController(DocumentRepository repository) {
        this.repository = repository;
    }

    @GetMapping
    public List<DocumentSummary> list() {
        return repository.list();
    }

    @GetMapping("/{id}")
    public DocumentDetail get(@PathVariable String id) {
        if (!SAFE_ID.matcher(id).matches()) {
            throw ApiException.badRequest("Not a document id: " + id);
        }
        return repository.find(id).orElseThrow(() -> ApiException.notFound("No document " + id));
    }
}
