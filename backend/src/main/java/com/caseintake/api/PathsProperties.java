package com.caseintake.api;

import java.nio.file.Path;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Plain strings: Spring's String-to-Path conversion goes through resource loading and breaks "../" in a jar. */
@ConfigurationProperties("caseintake.paths")
public record PathsProperties(String catalog, String documents, String out, String review) {

    public Path catalogFile() {
        return Path.of(catalog);
    }

    public Path documentsDir() {
        return Path.of(documents);
    }

    public Path outDir() {
        return Path.of(out);
    }

    public Path reviewDir() {
        return Path.of(review);
    }
}
