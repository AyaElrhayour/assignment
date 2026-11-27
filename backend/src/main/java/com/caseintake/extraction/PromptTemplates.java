package com.caseintake.extraction;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

/** Static system-prompt text; the catalog-generated field guide replaces {@link #FIELD_GUIDE_PLACEHOLDER}. */
public record PromptTemplates(String extractSystem, String verifySystem) {
    public static final String FIELD_GUIDE_PLACEHOLDER = "{{FIELD_GUIDE}}";

    public static PromptTemplates fromClasspath() {
        return new PromptTemplates(resource("prompts/extract-system.md"), resource("prompts/verify-system.md"));
    }

    private static String resource(String name) {
        try (InputStream in = PromptTemplates.class.getClassLoader().getResourceAsStream(name)) {
            if (in == null) {
                throw new IllegalStateException("missing prompt resource " + name);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
