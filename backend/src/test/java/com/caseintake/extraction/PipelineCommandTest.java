package com.caseintake.extraction;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.caseintake.llm.ProviderFactory.Mode;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PipelineCommandTest {

    @TempDir
    Path dir;

    private final ByteArrayOutputStream out = new ByteArrayOutputStream();
    private final ByteArrayOutputStream err = new ByteArrayOutputStream();

    private int run(String... args) {
        return PipelineCommand.run(args, new PrintStream(out, true, StandardCharsets.UTF_8),
                new PrintStream(err, true, StandardCharsets.UTF_8));
    }

    @Test
    void parsesAllOptions() {
        PipelineCommand.Options o = PipelineCommand.parse(new String[] {"--mode", "live", "--docs", "d",
                "--catalog", "c.json", "--out", "o", "--fixtures", "f", "--only", "D01, D02"});

        assertThat(o.mode()).isEqualTo(Mode.LIVE);
        assertThat(o.docs()).isEqualTo(Path.of("d"));
        assertThat(o.catalog()).isEqualTo(Path.of("c.json"));
        assertThat(o.out()).isEqualTo(Path.of("o"));
        assertThat(o.fixtures()).isEqualTo(Path.of("f"));
        assertThat(o.only()).isEqualTo(Set.of("D01", "D02"));
    }

    @Test
    void duplicatesOnlyIsAFlagWithoutAValue() {
        PipelineCommand.Options o = PipelineCommand.parse(new String[] {"--mode", "live", "--duplicates-only",
                "--out", "o"});

        assertThat(o.duplicatesOnly()).isTrue();
        assertThat(o.out()).isEqualTo(Path.of("o"));
        assertThat(PipelineCommand.parse(new String[0]).duplicatesOnly()).isFalse();
    }

    @Test
    void defaultsToReplayOfTheRepositoryLayout() {
        PipelineCommand.Options o = PipelineCommand.parse(new String[0]);

        assertThat(o.mode()).isEqualTo(Mode.REPLAY);
        assertThat(o.docs()).isEqualTo(Path.of("documents"));
        assertThat(o.catalog()).isEqualTo(Path.of("catalog/field_catalog.json"));
        assertThat(o.out()).isEqualTo(Path.of("out"));
        assertThat(o.fixtures()).isEqualTo(Path.of("fixtures"));
        assertThat(o.only()).isEmpty();
    }

    @Test
    void rejectsUnknownOptionsAndMissingValues() {
        assertThatThrownBy(() -> PipelineCommand.parse(new String[] {"--bogus", "x"}))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> PipelineCommand.parse(new String[] {"--docs"}))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> PipelineCommand.parse(new String[] {"--mode", "dry"}))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void badArgumentsExitWithUsage() {
        assertThat(run("--bogus")).isEqualTo(2);
        assertThat(err.toString(StandardCharsets.UTF_8)).contains("usage");
    }

    @Test
    void unreadableCatalogExitsNonZero() throws Exception {
        Files.createDirectories(dir.resolve("docs"));

        int code = run("--catalog", dir.resolve("missing.json").toString(), "--docs", dir.resolve("docs").toString());

        assertThat(code).isEqualTo(2);
        assertThat(err.toString(StandardCharsets.UTF_8)).contains("missing.json");
    }

    @Test
    void missingDocsDirectoryExitsNonZero() {
        int code = run("--catalog", "../catalog/field_catalog.json", "--docs", dir.resolve("nope").toString());

        assertThat(code).isEqualTo(2);
        assertThat(err.toString(StandardCharsets.UTF_8)).contains("nope");
    }
}
