package com.caseintake.extraction;

import com.caseintake.catalog.Catalog;
import com.caseintake.injection.InjectionDetector;
import com.caseintake.llm.LlmException;
import com.caseintake.llm.LlmProvider;
import com.caseintake.llm.LlmRequest;
import com.caseintake.llm.LlmResponse;
import com.caseintake.llm.MissingRecordingException;
import com.caseintake.llm.RecordedFailureException;
import com.caseintake.output.DocumentOutput;
import com.caseintake.text.DocumentText;
import com.caseintake.text.Span;
import com.fasterxml.jackson.databind.JsonNode;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Read, detect suspect text, extract, verify, merge, post-process. */
public final class DocumentPipeline {
    public static final String UNSUPPORTED_FORMAT = "unsupported_format";
    public static final String EXTRACTION_FAILED = "extraction_failed";
    public static final String NO_RECORDING = "no_recording";
    public static final String VERIFICATION_FAILED = "verification_failed";
    private static final RawExtraction NOTHING = new RawExtraction(List.of(), null, List.of());
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Logger LOG = LoggerFactory.getLogger(DocumentPipeline.class);

    private final Catalog catalog;
    private final LlmProvider provider;
    private final PromptBuilder prompts;
    private final InjectionDetector detector;
    private final PostProcessor postProcessor;
    private final String configuredModel;
    private final Supplier<String> nonces;

    private record Exchange<T>(String model, T value) {}

    public DocumentPipeline(Catalog catalog, LlmProvider provider, PromptBuilder prompts, InjectionDetector detector,
            PostProcessor postProcessor, String configuredModel, Supplier<String> nonces) {
        this.catalog = catalog;
        this.provider = provider;
        this.prompts = prompts;
        this.detector = detector;
        this.postProcessor = postProcessor;
        this.configuredModel = configuredModel;
        this.nonces = nonces;
    }

    public static String randomNonce() {
        byte[] b = new byte[8];
        RANDOM.nextBytes(b);
        return HexFormat.of().formatHex(b);
    }

    public DocumentOutput run(SourceDoc doc) {
        String id = doc.id();
        if (doc.txt().isEmpty()) {
            return new DocumentOutput(id, catalog.version(), configuredModel, List.of(UNSUPPORTED_FORMAT), List.of());
        }
        DocumentText text = new DocumentText(read(doc));
        List<Span> regions = detector.detect(text);
        Exchange<RawExtraction> draft;
        try {
            draft = call(() -> prompts.extract(id, text, nonces.get()), ExtractionParser::parse);
        } catch (MissingRecordingException e) {
            return postProcessor.process(id, configuredModel, text, regions, NOTHING, List.of(NO_RECORDING));
        } catch (LlmException e) {
            LOG.warn("{}: extraction failed: {}", id, e.getMessage());
            String model = e instanceof RecordedFailureException r && r.providerModel() != null
                    ? r.providerModel() : configuredModel;
            return postProcessor.process(id, model, text, regions, NOTHING, List.of(EXTRACTION_FAILED));
        }
        Verification verification = null;
        List<String> codeFlags = List.of();
        try {
            verification = call(() -> prompts.verify(id, text, nonces.get(), draft.value()),
                    VerificationParser::parse).value();
        } catch (LlmException e) {
            LOG.warn("{}: verification failed, keeping the unverified draft: {}", id, e.getMessage());
            codeFlags = List.of(VERIFICATION_FAILED);
        }
        return postProcessor.process(id, draft.model(), text, regions,
                VerdictMerger.merge(draft.value(), verification), codeFlags);
    }

    /** One repair retry for a failed or unparseable call; a missing recording is final. */
    private <T> Exchange<T> call(Supplier<LlmRequest> request, Function<JsonNode, T> parse) {
        try {
            return once(request, parse);
        } catch (MissingRecordingException e) {
            throw e;
        } catch (LlmException e) {
            LOG.warn("retrying after: {}", e.getMessage());
            return once(request, parse);
        }
    }

    private <T> Exchange<T> once(Supplier<LlmRequest> request, Function<JsonNode, T> parse) {
        LlmResponse r = provider.complete(request.get());
        return new Exchange<>(r.providerModel(), parse.apply(r.toolInput()));
    }

    private static String read(SourceDoc doc) {
        try {
            return Files.readString(doc.txt().orElseThrow(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
