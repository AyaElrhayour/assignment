package com.caseintake.api;

import com.caseintake.output.OutputWriter;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class DuplicatesController {
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final PathsProperties paths;

    public DuplicatesController(PathsProperties paths) {
        this.paths = paths;
    }

    @GetMapping("/api/duplicates")
    public JsonNode duplicates() {
        Path file = paths.outDir().resolve(OutputWriter.DUPLICATES_FILE);
        if (!Files.isRegularFile(file)) {
            return MAPPER.createObjectNode().set("groups", MAPPER.createArrayNode());
        }
        try {
            return MAPPER.readTree(file.toFile());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
