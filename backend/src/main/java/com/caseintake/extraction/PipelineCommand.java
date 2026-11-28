package com.caseintake.extraction;

import com.caseintake.catalog.Catalog;
import com.caseintake.catalog.CatalogException;
import com.caseintake.catalog.CatalogLoader;
import com.caseintake.injection.InjectionDetector;
import com.caseintake.llm.LlmException;
import com.caseintake.llm.LlmProperties;
import com.caseintake.llm.LlmProvider;
import com.caseintake.llm.ProviderFactory;
import com.caseintake.llm.ProviderFactory.Mode;
import com.caseintake.output.DocumentOutput;
import com.caseintake.output.DuplicateGroup;
import com.caseintake.output.Flags;
import com.caseintake.output.OutputWriter;
import java.io.IOException;
import java.io.PrintStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.core.env.StandardEnvironment;

public final class PipelineCommand {
    static final String USAGE = "usage: pipeline [--mode replay|live] [--docs DIR] [--catalog FILE] [--out DIR] "
            + "[--fixtures DIR] [--only ID,ID] [--duplicates-only]";

    public record Options(Mode mode, Path docs, Path catalog, Path out, Path fixtures, Set<String> only,
                          boolean duplicatesOnly) {}

    private PipelineCommand() {}

    public static int run(String[] args, PrintStream out, PrintStream err) {
        Options o;
        try {
            o = parse(args);
        } catch (IllegalArgumentException e) {
            err.println(e.getMessage());
            err.println(USAGE);
            return 2;
        }
        Catalog catalog;
        try {
            catalog = CatalogLoader.load(o.catalog());
        } catch (CatalogException e) {
            err.println(e.getMessage());
            return 2;
        }
        if (!Files.isDirectory(o.docs())) {
            err.println("documents directory not found: " + o.docs());
            return 2;
        }
        LlmProperties props = LlmProperties.load(new StandardEnvironment());
        PromptBuilder prompts = new PromptBuilder(catalog, PromptTemplates.fromClasspath());
        LlmProvider provider;
        try {
            provider = ProviderFactory.create(props, o.mode(), o.fixtures(), prompts.promptVersion());
        } catch (LlmException e) {
            err.println(e.getMessage());
            return 2;
        }
        return execute(o, catalog, prompts, provider, props.providerId(), out);
    }

    static int execute(Options o, Catalog catalog, PromptBuilder prompts, LlmProvider provider,
            String configuredModel, PrintStream out) {
        DocumentPipeline pipeline = new DocumentPipeline(catalog, provider, prompts,
                InjectionDetector.fromClasspath(), new PostProcessor(catalog), configuredModel,
                DocumentPipeline::randomNonce);
        for (SourceDoc doc : DocumentSource.discover(o.docs())) {
            if (o.duplicatesOnly() || !o.only().isEmpty() && !o.only().contains(doc.id())) {
                continue;
            }
            DocumentOutput result = pipeline.run(doc);
            if (o.mode() == Mode.REPLAY && result.flags().contains(Flags.NO_RECORDING)) {
                out.println(doc.id() + "  skipped: no recording");
                continue;
            }
            OutputWriter.write(result, o.out());
            out.println(doc.id() + "  cases=" + result.cases().size() + "  flags=" + result.flags());
        }
        writeDuplicates(o, catalog, provider, out);
        return 0;
    }

    /** Runs over every output in the out directory, so a partial live run still compares all documents. */
    private static void writeDuplicates(Options o, Catalog catalog, LlmProvider provider, PrintStream out) {
        List<DocumentOutput> outputs = readOutputs(o.out());
        Map<String, DocumentOutput> byId = new HashMap<>();
        outputs.forEach(d -> byId.put(d.documentId(), d));
        Map<String, String> texts = new HashMap<>();
        for (SourceDoc doc : DocumentSource.discover(o.docs())) {
            texts.put(doc.id(), doc.txt().map(PipelineCommand::readText).orElse(""));
        }
        DuplicateConfirmer confirmer = new DuplicateConfirmer(provider, DocumentPipeline::randomNonce);
        List<DuplicateGroup> groups = new ArrayList<>();
        for (DuplicateFinder.Candidate c : DuplicateFinder.candidates(catalog, outputs)) {
            confirmer.confirm(c, byId.get(c.docA()), byId.get(c.docB()), texts.getOrDefault(c.docA(), ""),
                    texts.getOrDefault(c.docB(), "")).ifPresent(groups::add);
        }
        OutputWriter.writeDuplicates(groups, o.out());
        out.println("duplicates: " + (groups.isEmpty() ? "none" : groups.stream()
                .map(g -> String.join("+", g.documentIds()) + " (" + g.confidence() + ")")
                .collect(Collectors.joining(", "))));
    }

    private static List<DocumentOutput> readOutputs(Path outDir) {
        if (!Files.isDirectory(outDir)) {
            return List.of();
        }
        try (Stream<Path> files = Files.list(outDir)) {
            List<DocumentOutput> outputs = new ArrayList<>();
            for (Path f : files.sorted().toList()) {
                String name = f.getFileName().toString();
                if (name.endsWith(".json") && !name.equals(OutputWriter.DUPLICATES_FILE)) {
                    outputs.add(OutputWriter.read(f));
                }
            }
            return outputs;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String readText(Path txt) {
        try {
            return Files.readString(txt, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static Options parse(String[] args) {
        Mode mode = Mode.REPLAY;
        Path docs = Path.of("documents");
        Path catalog = Path.of("catalog/field_catalog.json");
        Path out = Path.of("out");
        Path fixtures = Path.of("fixtures");
        Set<String> only = Set.of();
        boolean duplicatesOnly = false;
        for (int i = 0; i < args.length; i += 2) {
            if (args[i].equals("--duplicates-only")) {
                duplicatesOnly = true;
                i--;
                continue;
            }
            if (i + 1 >= args.length) {
                throw new IllegalArgumentException("missing value for " + args[i]);
            }
            String value = args[i + 1];
            switch (args[i]) {
                case "--mode" -> mode = mode(value);
                case "--docs" -> docs = Path.of(value);
                case "--catalog" -> catalog = Path.of(value);
                case "--out" -> out = Path.of(value);
                case "--fixtures" -> fixtures = Path.of(value);
                case "--only" -> only = Arrays.stream(value.split(",")).map(String::trim).filter(s -> !s.isEmpty())
                        .collect(Collectors.toUnmodifiableSet());
                default -> throw new IllegalArgumentException("unknown option " + args[i]);
            }
        }
        return new Options(mode, docs, catalog, out, fixtures, only, duplicatesOnly);
    }

    private static Mode mode(String value) {
        try {
            return Mode.valueOf(value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("mode must be replay or live, not " + value);
        }
    }
}
