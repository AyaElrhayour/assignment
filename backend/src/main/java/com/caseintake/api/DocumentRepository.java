package com.caseintake.api;

import com.caseintake.catalog.Catalog;
import com.caseintake.catalog.FieldDef;
import com.caseintake.extraction.DocumentSource;
import com.caseintake.extraction.SourceDoc;
import com.caseintake.output.OutputWriter;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;

/** Reads the committed outputs and source texts on every call, so a fresh replay shows without a restart. */
@Repository
public class DocumentRepository {
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final Logger LOG = LoggerFactory.getLogger(DocumentRepository.class);
    private static final String SUFFIX = ".json";

    private final PathsProperties paths;
    private final Catalog catalog;
    private final ReviewStore reviews;

    public DocumentRepository(PathsProperties paths, Catalog catalog, ReviewStore reviews) {
        this.paths = paths;
        this.catalog = catalog;
        this.reviews = reviews;
    }

    public List<DocumentSummary> list() {
        List<DocumentSummary> out = new ArrayList<>();
        for (Path file : outputFiles()) {
            String id = idOf(file);
            readOutput(file).ifPresent(extraction -> out.add(new DocumentSummary(id, title(id, text(id)),
                    extraction.path("cases").size(), flags(extraction), progress(id, extraction))));
        }
        return out;
    }

    public Optional<DocumentDetail> find(String id) {
        Path file = paths.outDir().resolve(id + SUFFIX);
        if (!Files.isRegularFile(file) || file.getFileName().toString().equals(OutputWriter.DUPLICATES_FILE)) {
            return Optional.empty();
        }
        String text = text(id);
        return readOutput(file).map(extraction -> new DocumentDetail(id, title(id, text), text, extraction,
                reviews.read(id)));
    }

    /** Decisions on catalog fields of cases the output holds; stale entries (removed field or case) do not count. */
    private Progress progress(String id, JsonNode extraction) {
        JsonNode review = reviews.read(id);
        int reviewed = 0;
        for (JsonNode c : extraction.path("cases")) {
            JsonNode decided = review.path(c.path("case_index").asText());
            for (FieldDef f : catalog.fields()) {
                if (decided.has(f.id())) {
                    reviewed++;
                }
            }
        }
        return new Progress(reviewed, extraction.path("cases").size() * catalog.fields().size());
    }

    private List<Path> outputFiles() {
        if (!Files.isDirectory(paths.outDir())) {
            return List.of();
        }
        try (Stream<Path> s = Files.list(paths.outDir())) {
            return s.filter(p -> p.getFileName().toString().endsWith(SUFFIX))
                    .filter(p -> !p.getFileName().toString().equals(OutputWriter.DUPLICATES_FILE)).sorted().toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static Optional<JsonNode> readOutput(Path file) {
        try {
            return Optional.of(MAPPER.readTree(file.toFile()));
        } catch (IOException e) {
            LOG.warn("skipping unreadable output {}: {}", file, e.getMessage());
            return Optional.empty();
        }
    }

    private String text(String id) {
        if (!Files.isDirectory(paths.documentsDir())) {
            return "";
        }
        Optional<Path> txt = DocumentSource.discover(paths.documentsDir()).stream().filter(d -> d.id().equals(id))
                .findFirst().flatMap(SourceDoc::txt);
        if (txt.isEmpty()) {
            return "";
        }
        try {
            return Files.readString(txt.get(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String title(String id, String text) {
        String t = TitleExtractor.title(text);
        return t == null ? id : t;
    }

    private static List<String> flags(JsonNode extraction) {
        List<String> flags = new ArrayList<>();
        extraction.path("flags").forEach(f -> flags.add(f.asText()));
        return flags;
    }

    private static String idOf(Path file) {
        String name = file.getFileName().toString();
        return name.substring(0, name.length() - SUFFIX.length());
    }
}
