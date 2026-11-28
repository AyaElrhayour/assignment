package com.caseintake.api;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

final class ApiFixtures {
    static final String CATALOG = """
            {"catalog_version":"api-1","sections":[{"id":"s1","label":"One"}],
             "fields":[{"id":"alpha_code","label":"Alpha","section":"s1","type":"coded",
                        "options":[{"code":"a_one","label":"One"}]}]}""";
    static final String A1 = """
            {
              "document_id" : "A1",
              "catalog_version" : "api-1",
              "model" : "anthropic/m",
              "flags" : [ "multiple_patients" ],
              "cases" : [ { "case_index" : 0, "label" : "P1", "fields" : { } },
                          { "case_index" : 1, "label" : "P2", "fields" : { } } ]
            }
            """;
    static final String B2 = """
            {"document_id":"B2","catalog_version":"api-1","model":"anthropic/m",
             "flags":["unsupported_format"],"cases":[]}
            """;
    static final String A1_TEXT = "From: x@example.test\nSubject: Rash after a tablet 😀\n\nBody.\n";

    private ApiFixtures() {}

    static PathsProperties paths(Path root) {
        return new PathsProperties(root.resolve("catalog.json").toString(), root.resolve("documents").toString(),
                root.resolve("out").toString(), root.resolve("review").toString());
    }

    static void write(Path root) {
        try {
            Files.writeString(root.resolve("catalog.json"), CATALOG);
            Path docs = Files.createDirectories(root.resolve("documents/sub"));
            Files.writeString(docs.resolve("A1.txt"), A1_TEXT);
            Files.writeString(docs.resolve("B2.pdf"), "%PDF");
            Files.writeString(docs.resolve("C3.txt"), "Not yet extracted.\n");
            Path out = Files.createDirectories(root.resolve("out"));
            Files.writeString(out.resolve("B2.json"), B2);
            Files.writeString(out.resolve("A1.json"), A1);
            Files.writeString(out.resolve("notes.txt"), "not an output");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
