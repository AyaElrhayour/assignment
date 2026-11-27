package com.caseintake.extraction;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DocumentSourceTest {

    @TempDir
    Path dir;

    private void touch(String rel) throws Exception {
        Path p = dir.resolve(rel);
        Files.createDirectories(p.getParent());
        Files.writeString(p, "x");
    }

    @Test
    void groupsFilesByBasenameRecursivelyAndSortsById() throws Exception {
        touch("B1.txt");
        touch("B1.pdf");
        touch("A1.txt");
        touch("more/C1.pdf");
        touch("more/C2.txt");

        List<SourceDoc> docs = DocumentSource.discover(dir);

        assertThat(docs).extracting(SourceDoc::id).containsExactly("A1", "B1", "C1", "C2");
        SourceDoc b1 = docs.get(1);
        assertThat(b1.txt()).contains(dir.resolve("B1.txt"));
        assertThat(b1.others()).containsExactly(dir.resolve("B1.pdf"));
        SourceDoc c1 = docs.get(2);
        assertThat(c1.txt()).isEmpty();
        assertThat(c1.others()).containsExactly(dir.resolve("more/C1.pdf"));
    }

    @Test
    void hiddenFilesAreIgnored() throws Exception {
        touch(".DS_Store");
        touch("A1.txt");

        assertThat(DocumentSource.discover(dir)).extracting(SourceDoc::id).containsExactly("A1");
    }

    @Test
    void twoTextFilesWithTheSameIdAreAnError() throws Exception {
        touch("A1.txt");
        touch("sub/A1.txt");

        assertThatThrownBy(() -> DocumentSource.discover(dir)).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("A1");
    }
}
