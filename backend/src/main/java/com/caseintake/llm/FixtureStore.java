package com.caseintake.llm;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/** One file per document and stage: {@code <root>/<docId>/<stage>.json}. Credential fields never reach disk. */
public final class FixtureStore {
    private static final ObjectMapper MAPPER = new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT);
    private static final Pattern SAFE_NAME = Pattern.compile("[A-Za-z0-9][A-Za-z0-9_.-]*");
    private static final Set<String> CREDENTIAL_FIELDS = Set.of("x-api-key", "x-goog-api-key", "authorization",
            "api-key", "api_key", "apikey");

    private final Path root;
    private final Clock clock;

    public FixtureStore(Path root, Clock clock) {
        this.root = root;
        this.clock = clock;
    }

    public FixtureStore(Path root) {
        this(root, Clock.systemUTC());
    }

    public void save(LlmRequest r, LlmResponse resp, String promptVersion) {
        save(r, resp, promptVersion, false);
    }

    /** With {@code keepEarlier}, the exchange already on disk (from this run) moves into {@code earlier_attempts}. */
    public void save(LlmRequest r, LlmResponse resp, String promptVersion, boolean keepEarlier) {
        ObjectNode o = MAPPER.createObjectNode();
        o.put("provider_model", resp.providerModel());
        o.put("prompt_version", promptVersion);
        o.put("recorded_at", clock.instant().toString());
        o.put("attempts", resp.attempts());
        o.set("request", withoutCredentials(resp.rawRequest()));
        o.set("response", withoutCredentials(resp.rawResponse()));
        o.set("tool_input", resp.toolInput());
        write(r, o, keepEarlier);
    }

    /** A failed call is recorded too, so replay fails the same way and reproduces the live output. */
    public void saveFailure(LlmRequest r, String providerModel, String error, String promptVersion) {
        saveFailure(r, providerModel, error, promptVersion, false);
    }

    public void saveFailure(LlmRequest r, String providerModel, String error, String promptVersion,
            boolean keepEarlier) {
        ObjectNode o = MAPPER.createObjectNode();
        o.put("provider_model", providerModel);
        o.put("prompt_version", promptVersion);
        o.put("recorded_at", clock.instant().toString());
        o.put("error", error);
        write(r, o, keepEarlier);
    }

    private void write(LlmRequest r, ObjectNode o, boolean keepEarlier) {
        Path file = file(r.documentId(), r.stage());
        try {
            if (keepEarlier && Files.isRegularFile(file)) {
                o.set("earlier_attempts", earlierAttempts(file));
            }
            Files.createDirectories(file.getParent());
            Files.writeString(file, MAPPER.writeValueAsString(o).replace("\r\n", "\n") + "\n", StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static ArrayNode earlierAttempts(Path file) throws IOException {
        ObjectNode previous = (ObjectNode) MAPPER.readTree(Files.readString(file, StandardCharsets.UTF_8));
        ArrayNode attempts = previous.has("earlier_attempts") ? (ArrayNode) previous.remove("earlier_attempts")
                : MAPPER.createArrayNode();
        attempts.add(previous);
        return attempts;
    }

    public Optional<LlmResponse> load(String docId, String stage) {
        Path file = file(docId, stage);
        if (!Files.isRegularFile(file)) {
            return Optional.empty();
        }
        try {
            JsonNode o = MAPPER.readTree(Files.readString(file, StandardCharsets.UTF_8));
            if (o.has("error")) {
                throw new RecordedFailureException("recorded failure: " + o.get("error").asText(),
                        o.path("provider_model").asText(null));
            }
            return Optional.of(new LlmResponse(o.path("provider_model").asText(), o.get("tool_input"),
                    o.get("request"), o.get("response"), o.path("attempts").asInt()));
        } catch (IOException e) {
            throw new LlmException("unreadable recording for " + docId + " " + stage + ": " + e.getMessage(), e);
        }
    }

    private Path file(String docId, String stage) {
        return root.resolve(safe(docId)).resolve(safe(stage) + ".json");
    }

    private static String safe(String name) {
        if (name == null || !SAFE_NAME.matcher(name).matches()) {
            throw new IllegalArgumentException("not a safe fixture name: " + name);
        }
        return name;
    }

    private static JsonNode withoutCredentials(JsonNode node) {
        if (node == null) {
            return null;
        }
        JsonNode copy = node.deepCopy();
        strip(copy);
        return copy;
    }

    private static void strip(JsonNode node) {
        if (node.isObject()) {
            Iterator<Map.Entry<String, JsonNode>> it = node.fields();
            while (it.hasNext()) {
                Map.Entry<String, JsonNode> e = it.next();
                if (CREDENTIAL_FIELDS.contains(e.getKey().toLowerCase(Locale.ROOT))) {
                    it.remove();
                } else {
                    strip(e.getValue());
                }
            }
        } else if (node.isArray()) {
            node.forEach(FixtureStore::strip);
        }
    }
}
