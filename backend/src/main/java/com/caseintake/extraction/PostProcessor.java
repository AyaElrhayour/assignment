package com.caseintake.extraction;

import com.caseintake.catalog.Catalog;
import com.caseintake.catalog.FieldDef;
import com.caseintake.catalog.FieldType;
import com.caseintake.catalog.ValueValidator;
import com.caseintake.output.CaseOutput;
import com.caseintake.output.Confidence;
import com.caseintake.output.DocumentOutput;
import com.caseintake.output.FieldResult;
import com.caseintake.output.Provenance;
import com.caseintake.output.Status;
import com.caseintake.text.DocumentText;
import com.caseintake.text.QuoteLocator;
import com.caseintake.text.Span;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.BigIntegerNode;
import com.fasterxml.jackson.databind.node.DecimalNode;
import com.fasterxml.jackson.databind.node.IntNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.LongNode;
import com.fasterxml.jackson.databind.node.TextNode;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class PostProcessor {
    public static final String INJECTION_FLAG = "possible_prompt_injection";
    public static final String NO_CASE_FLAG = "no_reportable_case";
    /** The output schema has no reason field; flags allow free text, so the reviewer sees why there is no case. */
    public static final String NO_CASE_REASON_PREFIX = "no_case_reason: ";
    private static final Set<String> NO_CASE_EXPLAINED_BY = Set.of("no_adverse_event", "extraction_failed",
            "unsupported_format", "no_recording");
    private static final String MISSING_NOTE =
            "Not in the model output for this document; the field may be newer than the recording.";
    private static final String NO_QUOTE_NOTE = "No quote from the model could be found in the document.";
    private static final String INJECTION_NOTE =
            "Only supported by text that looks like an instruction to automated systems.";
    private static final String COMPUTED_NOTE = "Value computed from the quoted text, not stated in it.";
    private static final Pattern DECIMAL_TEXT = Pattern.compile("-?\\d+(\\.\\d+)?");
    private static final Logger LOG = LoggerFactory.getLogger(PostProcessor.class);

    private final Catalog catalog;

    public PostProcessor(Catalog catalog) {
        this.catalog = catalog;
    }

    public DocumentOutput process(String docId, String model, DocumentText text, List<Span> suspectRegions,
            RawExtraction merged, List<String> codeFlags) {
        QuoteLocator locator = new QuoteLocator(text);
        List<RawCase> rawCases = merged.cases() == null ? List.of() : merged.cases();
        List<CaseOutput> cases = new ArrayList<>();
        for (int i = 0; i < rawCases.size(); i++) {
            RawCase rc = rawCases.get(i);
            String label = rc.label() == null || rc.label().isBlank() ? "Case " + (i + 1) : rc.label();
            cases.add(new CaseOutput(i, label, processCase(docId, rc, text, locator, suspectRegions)));
        }
        TreeSet<String> flags = new TreeSet<>(codeFlags);
        if (merged.documentFlags() != null) {
            flags.addAll(merged.documentFlags());
        }
        if (!suspectRegions.isEmpty()) {
            flags.add(INJECTION_FLAG);
        }
        if (cases.isEmpty() && flags.stream().noneMatch(NO_CASE_EXPLAINED_BY::contains)) {
            flags.add(NO_CASE_FLAG);
        }
        if (cases.isEmpty() && merged.noCaseReason() != null && !merged.noCaseReason().isBlank()) {
            flags.add(NO_CASE_REASON_PREFIX + merged.noCaseReason().strip());
        }
        return new DocumentOutput(docId, catalog.version(), model, List.copyOf(flags), cases);
    }

    private LinkedHashMap<String, FieldResult> processCase(String docId, RawCase rc, DocumentText text,
            QuoteLocator locator, List<Span> suspectRegions) {
        Map<String, RawField> raw = rc.fields() == null ? Map.of() : rc.fields();
        raw.keySet().stream().filter(id -> catalog.field(id).isEmpty())
                .forEach(id -> LOG.info("{}: dropped field {} not in the catalog", docId, id));
        OptionalInt anchor = anchor(raw.values(), locator);
        LinkedHashMap<String, FieldResult> results = new LinkedHashMap<>();
        LinkedHashMap<String, CoCitedCoupling.Downgrade> downgraded = new LinkedHashMap<>();
        for (FieldDef f : catalog.fields()) {
            RawField rf = raw.get(f.id());
            if (rf == null) {
                results.put(f.id(), FieldResult.unknown(MISSING_NOTE));
                continue;
            }
            String status = rf.status() == null ? null : rf.status().trim();
            if ("unknown".equals(status)) {
                results.put(f.id(), FieldResult.unknown(rf.note()));
            } else if ("conflict".equals(status)) {
                results.put(f.id(), FieldResult.conflict(rf.note(),
                        provenance(ground(rf.quotes(), locator, anchor), text)));
            } else if (!"extracted".equals(status)) {
                results.put(f.id(), FieldResult.unknown("Model returned an invalid status " + rf.status() + "."));
            } else {
                List<Span> spans = ground(rf.quotes(), locator, anchor);
                FieldResult r = extracted(f, rf, spans, text, suspectRegions);
                if (r.status() != Status.EXTRACTED) {
                    downgraded.put(f.id(), new CoCitedCoupling.Downgrade(f.label(), spans));
                }
                results.put(f.id(), r);
            }
        }
        return CoCitedCoupling.apply(results, downgraded);
    }

    private static FieldResult extracted(FieldDef f, RawField rf, List<Span> spans, DocumentText text,
            List<Span> suspectRegions) {
        JsonNode value = coerce(f.type(), rf.value());
        Optional<String> invalid = ValueValidator.validate(f, value);
        if (invalid.isPresent()) {
            String shown = rf.value() == null ? "null" : rf.value().toString();
            return FieldResult.unknown("Value " + shown + " failed catalog validation: " + invalid.get() + ".");
        }
        if (spans.isEmpty()) {
            return FieldResult.unknown(NO_QUOTE_NOTE);
        }
        if (!suspectRegions.isEmpty()
                && spans.stream().allMatch(s -> suspectRegions.stream().anyMatch(s::within))) {
            return FieldResult.unknown(INJECTION_NOTE);
        }
        List<Provenance> provenance = provenance(spans, text);
        Confidence confidence = Confidence.parse(rf.confidence()).orElse(Confidence.LOW);
        String note = rf.note();
        if (!StatedValue.isStated(f.type(), value, provenance.stream().map(Provenance::quote).toList())) {
            confidence = Confidence.LOW;
            note = note == null ? COMPUTED_NOTE : note + "; " + COMPUTED_NOTE;
        }
        return FieldResult.extracted(value, confidence, provenance, note);
    }

    private static List<Provenance> provenance(List<Span> spans, DocumentText text) {
        return spans.stream().map(s -> new Provenance(text.slice(s), s.start(), s.end())).toList();
    }

    private static List<Span> ground(List<String> quotes, QuoteLocator locator, OptionalInt anchor) {
        LinkedHashSet<Span> spans = new LinkedHashSet<>();
        for (String q : quotes == null ? List.<String>of() : quotes) {
            locator.locate(q, anchor).ifPresent(spans::add);
        }
        return List.copyOf(spans);
    }

    /** Median start of the case's quotes that occur only once, so repeated quotes resolve near the case. */
    private static OptionalInt anchor(Iterable<RawField> fields, QuoteLocator locator) {
        List<Integer> starts = new ArrayList<>();
        for (RawField rf : fields) {
            for (String q : rf.quotes() == null ? List.<String>of() : rf.quotes()) {
                Optional<Span> first = locator.locate(q, OptionalInt.of(0));
                Optional<Span> last = locator.locate(q, OptionalInt.of(Integer.MAX_VALUE));
                if (first.isPresent() && first.equals(last)) {
                    starts.add(first.get().start());
                }
            }
        }
        if (starts.isEmpty()) {
            return OptionalInt.empty();
        }
        starts.sort(null);
        return OptionalInt.of(starts.get(starts.size() / 2));
    }

    private static JsonNode coerce(FieldType type, JsonNode value) {
        if (value == null) {
            return null;
        }
        return switch (type) {
            case INTEGER, NUMBER -> {
                if (value.isTextual() && DECIMAL_TEXT.matcher(value.asText().trim()).matches()) {
                    BigDecimal d = new BigDecimal(value.asText().trim());
                    yield type == FieldType.INTEGER && d.stripTrailingZeros().scale() > 0 ? value : number(d);
                }
                yield value;
            }
            case STRING, DATE, CODED -> value.isTextual() ? TextNode.valueOf(value.asText().trim()) : value;
            case STRING_LIST, CODED_MULTI -> {
                if (!value.isArray()) {
                    yield value;
                }
                ArrayNode out = JsonNodeFactory.instance.arrayNode();
                value.forEach(x -> out.add(x.isTextual() ? TextNode.valueOf(x.asText().trim()) : x));
                yield out;
            }
        };
    }

    private static JsonNode number(BigDecimal d) {
        BigDecimal s = d.stripTrailingZeros();
        if (s.scale() > 0) {
            return DecimalNode.valueOf(s);
        }
        BigInteger i = s.toBigIntegerExact();
        if (i.bitLength() < Integer.SIZE) {
            return IntNode.valueOf(i.intValue());
        }
        return i.bitLength() < Long.SIZE ? LongNode.valueOf(i.longValue()) : BigIntegerNode.valueOf(i);
    }
}
