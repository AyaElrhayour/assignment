package com.caseintake.extraction;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;

final class E2eFiles {
    static final ObjectMapper MAPPER = new ObjectMapper();
    static final String MISSING_NOTE =
            "Not in the model output for this document; the field may be newer than the recording.";

    private E2eFiles() {}

    static Path resource(String rel) {
        try {
            return Path.of(E2eFiles.class.getResource("/e2e/" + rel).toURI());
        } catch (URISyntaxException e) {
            throw new IllegalStateException(e);
        }
    }

    static Path copyDocs(Path target) {
        try {
            Files.createDirectories(target);
            try (Stream<Path> s = Files.list(resource("docs"))) {
                for (Path p : s.toList()) {
                    Files.copy(p, target.resolve(p.getFileName()));
                }
            }
            return target;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static Path catalogVariant(Path target, Consumer<ObjectNode> change) {
        try {
            ObjectNode c = (ObjectNode) MAPPER.readTree(resource("catalog.json").toFile());
            change.accept(c);
            MAPPER.writeValue(target.toFile(), c);
            return target;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static JsonNode read(Path p) {
        try {
            return MAPPER.readTree(p.toFile());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static List<String> fileNames(Path dir) {
        try (Stream<Path> s = Files.list(dir)) {
            return s.map(p -> p.getFileName().toString()).sorted().toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static String text(Path p) {
        try {
            return Files.readString(p);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
