package com.caseintake.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CatalogLoaderTest {

    @Test
    void loadsRealCatalog() {
        Catalog c = CatalogLoader.load(Path.of("../catalog/field_catalog.json"));
        assertThat(c.fields()).hasSize(16);
        assertThat(c.version()).isEqualTo("1.0");
        assertThat(c.sections()).extracting(SectionDef::id).containsExactly("patient", "drug", "event", "report");
        assertThat(c.raw().get("fields")).hasSize(16);
        FieldDef first = c.fields().get(0);
        assertThat(c.field(first.id())).contains(first);
        assertThat(c.field("no_such_field")).isEmpty();
    }

    @Test
    void unknownTypeNamesFieldAndType(@TempDir Path dir) throws Exception {
        Path p = dir.resolve("c.json");
        Files.writeString(p, """
                {"catalog_version":"9","sections":[],
                 "fields":[{"id":"x_field","label":"X","section":"s","type":"blob"}]}""");
        assertThatThrownBy(() -> CatalogLoader.load(p))
                .isInstanceOf(CatalogException.class)
                .hasMessageContaining("x_field")
                .hasMessageContaining("blob");
    }
}
