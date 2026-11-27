package com.caseintake.extraction;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.stream.Stream;

public final class DocumentSource {

    private DocumentSource() {}

    public static List<SourceDoc> discover(Path docsDir) {
        List<Path> files;
        try (Stream<Path> s = Files.walk(docsDir)) {
            files = s.filter(Files::isRegularFile).filter(p -> !p.getFileName().toString().startsWith("."))
                    .sorted().toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        Map<String, Path> txt = new TreeMap<>();
        Map<String, List<Path>> others = new TreeMap<>();
        for (Path f : files) {
            String name = f.getFileName().toString();
            int dot = name.lastIndexOf('.');
            String id = dot > 0 ? name.substring(0, dot) : name;
            others.putIfAbsent(id, new ArrayList<>());
            if (name.endsWith(".txt")) {
                Path previous = txt.put(id, f);
                if (previous != null) {
                    throw new IllegalStateException("two text files for document " + id + ": " + previous + ", " + f);
                }
            } else {
                others.get(id).add(f);
            }
        }
        return others.entrySet().stream()
                .map(e -> new SourceDoc(e.getKey(), Optional.ofNullable(txt.get(e.getKey())),
                        List.copyOf(e.getValue())))
                .toList();
    }
}
