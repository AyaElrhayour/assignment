package com.caseintake.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import com.caseintake.catalog.CatalogLoader;
import java.nio.file.Path;
import java.time.Clock;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DocumentRepositoryTest {

    @TempDir
    Path root;

    private DocumentRepository repo;
    private ReviewStore store;

    @BeforeEach
    void setUp() {
        ApiFixtures.write(root);
        store = new ReviewStore(root.resolve("review"), Clock.systemUTC());
        repo = new DocumentRepository(ApiFixtures.paths(root), CatalogLoader.load(root.resolve("catalog.json")),
                store);
    }

    @Test
    void listsOnlyDocumentsWithAnOutputSortedById() {
        List<DocumentSummary> docs = repo.list();

        assertThat(docs).extracting(DocumentSummary::id).containsExactly("A1", "B2");
        assertThat(docs.get(0)).isEqualTo(new DocumentSummary("A1", "Rash after a tablet 😀", 2,
                List.of("multiple_patients"), new Progress(0, 2)));
        assertThat(docs.get(1)).isEqualTo(new DocumentSummary("B2", "B2", 0, List.of("unsupported_format"),
                new Progress(0, 0)));
    }

    @Test
    void detailCarriesTheTextAndTheOutputAsIs() throws Exception {
        DocumentDetail d = repo.find("A1").orElseThrow();

        assertThat(d.id()).isEqualTo("A1");
        assertThat(d.title()).isEqualTo("Rash after a tablet 😀");
        assertThat(d.text()).isEqualTo(ApiFixtures.A1_TEXT);
        assertThat(d.extraction()).isEqualTo(new com.fasterxml.jackson.databind.ObjectMapper()
                .readTree(ApiFixtures.A1));
    }

    @Test
    void progressCountsReviewedCatalogFieldsOfExistingCases() {
        store.set("A1", 0, "alpha_code", "accept", null);
        store.set("A1", 7, "alpha_code", "accept", null);
        store.set("A1", 1, "gone_field", "accept", null);

        assertThat(repo.list().get(0).progress()).isEqualTo(new Progress(1, 2));
    }

    @Test
    void detailCarriesTheReviewState() {
        store.set("A1", 1, "alpha_code", "reject", null);

        assertThat(repo.find("A1").orElseThrow().review().at("/1/alpha_code/action").asText()).isEqualTo("reject");
        assertThat(repo.find("B2").orElseThrow().review()).isEmpty();
    }

    @Test
    void documentWithoutTextHasEmptyTextAndItsIdAsTitle() {
        DocumentDetail d = repo.find("B2").orElseThrow();

        assertThat(d.text()).isEmpty();
        assertThat(d.title()).isEqualTo("B2");
    }

    @Test
    void documentWithoutOutputIsNotFound() {
        assertThat(repo.find("C3")).isEmpty();
        assertThat(repo.find("Z9")).isEmpty();
    }

    @Test
    void theDuplicatesFileIsNotADocument() throws Exception {
        Files.writeString(root.resolve("out/duplicates.json"), "{\"groups\":[]}");

        assertThat(repo.list()).extracting(DocumentSummary::id).containsExactly("A1", "B2");
        assertThat(repo.find("duplicates")).isEmpty();
    }

    @Test
    void unreadableOutputIsSkippedInTheList() throws Exception {
        Files.writeString(root.resolve("out/D4.json"), "{broken");

        assertThat(repo.list()).extracting(DocumentSummary::id).containsExactly("A1", "B2");
    }

    @Test
    void relativePathsStayRelativeToTheWorkingDirectory() {
        PathsProperties p = new PathsProperties("../catalog/field_catalog.json", "../documents", "../out",
                "../review");

        assertThat(p.catalogFile()).isEqualTo(Path.of("../catalog/field_catalog.json"));
        assertThat(p.documentsDir()).isEqualTo(Path.of("../documents"));
        assertThat(p.outDir()).isEqualTo(Path.of("../out"));
        assertThat(p.reviewDir()).isEqualTo(Path.of("../review"));
    }

    @Test
    void missingOutputDirectoryMeansNoDocuments() {
        DocumentRepository empty = new DocumentRepository(new PathsProperties(root.resolve("catalog.json").toString(),
                root.resolve("documents").toString(), root.resolve("nowhere").toString(),
                root.resolve("review").toString()), CatalogLoader.load(root.resolve("catalog.json")), store);

        assertThat(empty.list()).isEmpty();
    }
}
