package com.caseintake.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Clock;

/**
 * Reviewer decisions per document, {@code <dir>/<docId>.json} as {@code {caseIndex: {fieldId: entry}}}. Kept
 * outside {@code out/} so replay stays reproducible.
 */
public class ReviewStore {
    private static final ObjectMapper MAPPER = new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT);

    private final Path dir;
    private final Clock clock;

    public ReviewStore(Path dir, Clock clock) {
        this.dir = dir;
        this.clock = clock;
    }

    public synchronized ObjectNode read(String docId) {
        Path file = file(docId);
        if (!Files.isRegularFile(file)) {
            return MAPPER.createObjectNode();
        }
        try {
            JsonNode node = MAPPER.readTree(file.toFile());
            return node instanceof ObjectNode o ? o : MAPPER.createObjectNode();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public synchronized JsonNode set(String docId, int caseIndex, String fieldId, String action, JsonNode value) {
        ObjectNode all = read(docId);
        ObjectNode byCase = all.has(key(caseIndex)) ? (ObjectNode) all.get(key(caseIndex))
                : all.putObject(key(caseIndex));
        ObjectNode entry = MAPPER.createObjectNode().put("action", action);
        if (value != null) {
            entry.set("value", value);
        }
        entry.put("at", clock.instant().toString());
        byCase.set(fieldId, entry);
        write(docId, all);
        return entry;
    }

    public synchronized void clear(String docId, int caseIndex, String fieldId) {
        ObjectNode all = read(docId);
        JsonNode byCase = all.get(key(caseIndex));
        if (byCase instanceof ObjectNode c && c.has(fieldId)) {
            c.remove(fieldId);
            if (c.isEmpty()) {
                all.remove(key(caseIndex));
            }
            write(docId, all);
        }
    }

    private void write(String docId, ObjectNode all) {
        try {
            Files.createDirectories(dir);
            Path tmp = Files.createTempFile(dir, docId, ".tmp");
            Files.writeString(tmp, MAPPER.writeValueAsString(all) + "\n", StandardCharsets.UTF_8);
            Files.move(tmp, file(docId), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private Path file(String docId) {
        return dir.resolve(docId + ".json");
    }

    private static String key(int caseIndex) {
        return Integer.toString(caseIndex);
    }
}
