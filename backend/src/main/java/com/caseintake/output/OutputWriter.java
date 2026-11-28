package com.caseintake.output;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.MapperFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.SerializationFeature;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.List;

/** Deterministic JSON reader/writer for one document's output (UTF-8, LF, trailing newline). */
public final class OutputWriter {
    private static final ObjectMapper MAPPER = new ObjectMapper()
            .setPropertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE)
            .setSerializationInclusion(JsonInclude.Include.NON_NULL)
            .enable(SerializationFeature.INDENT_OUTPUT)
            .disable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS)
            .disable(MapperFeature.SORT_PROPERTIES_ALPHABETICALLY);

    public static final String DUPLICATES_FILE = "duplicates.json";

    private OutputWriter() {}

    public static String toJson(DocumentOutput o) {
        try {
            return MAPPER.writeValueAsString(o).replace("\r\n", "\n") + "\n";
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static void write(DocumentOutput o, Path outDir) {
        try {
            Files.createDirectories(outDir);
            Files.writeString(outDir.resolve(o.documentId() + ".json"), toJson(o), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static void writeDuplicates(List<DuplicateGroup> groups, Path outDir) {
        try {
            Files.createDirectories(outDir);
            String json = MAPPER.writeValueAsString(Map.of("groups", groups)).replace("\r\n", "\n") + "\n";
            Files.writeString(outDir.resolve(DUPLICATES_FILE), json, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static DocumentOutput read(Path file) {
        try {
            return MAPPER.readValue(Files.readString(file, StandardCharsets.UTF_8), DocumentOutput.class);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
