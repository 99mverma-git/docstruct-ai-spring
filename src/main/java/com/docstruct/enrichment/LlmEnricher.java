package com.docstruct.enrichment;

import com.docstruct.common.ComponentType;
import com.docstruct.common.DocumentType;
import com.docstruct.common.TextUtils;
import com.docstruct.structuring.DraftComponent;
import com.docstruct.structuring.DraftDocument;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;

/**
 * Enrichment with an LLM through Spring AI.
 *
 * <p>Components are sent in batches with their index, type and (truncated) text. Spring AI's
 * structured output turns the model's JSON answer straight into the {@link LlmResponse} record,
 * so there is no hand-written JSON parsing. Anything the model leaves out or gets wrong (unknown
 * type, missing index) falls back to the rule-based enricher, and if the call fails completely
 * the whole document is enriched with rules, so processing never stops because of the LLM.
 */
public class LlmEnricher implements DocumentEnricher {

    private static final Logger log = LoggerFactory.getLogger(LlmEnricher.class);
    private static final int MAX_COMPONENT_CHARS = 600;

    private static final String SYSTEM_PROMPT = """
            You structure financial and regulatory documents (circulars, fund factsheets, annual reports, policies).
            For each numbered component decide:
            - type: one of PARAGRAPH, LIST, TABLE, NOTE, DISCLAIMER, DEFINITION, RISK_STATEMENT, REQUIREMENT.
              Keep LIST and TABLE for lists and tables. DISCLAIMER = legal/market-risk disclaimers.
              DEFINITION = defines a term. RISK_STATEMENT = describes a risk. REQUIREMENT = an obligation (shall, must).
            - tags: up to 6 short tags, using the prefixes topic:, regulation:, reference:, amount:, percentage:, date:, entity:
            - confidence: 0.0 to 1.0, how sure you are about the type.
            Return every component index you were given. Only use information in the text.
            """;

    private final ChatClient chatClient;
    private final RuleBasedEnricher fallback;
    private final int batchSize;

    public LlmEnricher(ChatClient chatClient, RuleBasedEnricher fallback, int batchSize) {
        this.chatClient = chatClient;
        this.fallback = fallback;
        this.batchSize = Math.max(1, batchSize);
    }

    /** The JSON shape we ask the model for. Spring AI generates the JSON schema from these records. */
    record LlmResponse(LlmMetadata metadata, List<LlmLabel> labels) {
    }

    record LlmMetadata(String documentType, String title, String issuer, String date, String summary) {
    }

    record LlmLabel(int index, String type, List<String> tags, double confidence) {
    }

    @Override
    public EnrichmentResult enrich(DraftDocument document) {
        try {
            return enrichWithLlm(document);
        } catch (RuntimeException e) {
            log.warn("LLM enrichment failed, falling back to rules: {}", e.getMessage());
            EnrichmentResult rules = fallback.enrich(document);
            return new EnrichmentResult(rules.metadata(), rules.labels(), "rules (LLM failed: " + TextUtils.truncate(e.getMessage(), 80) + ")");
        }
    }

    private EnrichmentResult enrichWithLlm(DraftDocument document) {
        List<DraftComponent> components = document.allComponents();
        Map<Integer, LlmLabel> answered = new HashMap<>();
        LlmMetadata metadata = null;

        for (int start = 0; start < components.size() || start == 0; start += batchSize) {
            int end = Math.min(components.size(), start + batchSize);
            LlmResponse response = chatClient.prompt()
                    .system(SYSTEM_PROMPT)
                    .user(userPrompt(document, components, start, end, start == 0))
                    .call()
                    .entity(LlmResponse.class);
            if (response == null) {
                continue;
            }
            if (start == 0) {
                metadata = response.metadata();
            }
            if (response.labels() != null) {
                for (LlmLabel label : response.labels()) {
                    if (label != null && label.index() >= start && label.index() < end) {
                        answered.put(label.index(), label);
                    }
                }
            }
            if (components.isEmpty()) {
                break;
            }
        }

        List<ComponentLabel> labels = new ArrayList<>();
        for (int i = 0; i < components.size(); i++) {
            labels.add(toLabel(i, components.get(i), answered.get(i)));
        }
        return new EnrichmentResult(toMetadata(document, metadata), labels, "llm");
    }

    private String userPrompt(DraftDocument document, List<DraftComponent> components, int start, int end, boolean withMetadata) {
        StringBuilder prompt = new StringBuilder();
        if (withMetadata) {
            prompt.append("Also fill metadata: documentType (REGULATORY_CIRCULAR, FUND_FACTSHEET, ANNUAL_REPORT, POLICY_DOCUMENT or OTHER), ")
                    .append("title, issuer (organisation that issued it), date (as written) and a summary of at most 2 sentences.\n");
            if (document.title() != null) {
                prompt.append("Detected title: ").append(document.title()).append('\n');
            }
        } else {
            prompt.append("Set metadata to null.\n");
        }
        prompt.append("\nComponents:\n");
        for (int i = start; i < end; i++) {
            DraftComponent component = components.get(i);
            prompt.append('[').append(i).append("] (").append(component.type()).append(") ")
                    .append(TextUtils.truncate(component.content().replace('\n', ' '), MAX_COMPONENT_CHARS))
                    .append('\n');
        }
        return prompt.toString();
    }

    private ComponentLabel toLabel(int index, DraftComponent component, LlmLabel label) {
        ComponentType type = label == null ? null : parseType(label.type());
        if (type == null) {
            return fallback.label(index, component);
        }
        // Lists and tables are known from the layout; the model may not turn them into something else.
        if (component.type() == ComponentType.TABLE || component.type() == ComponentType.LIST) {
            type = component.type();
        }
        List<String> tags = label.tags() == null ? List.of() : label.tags().stream().limit(8).toList();
        double confidence = Math.max(0.0, Math.min(1.0, label.confidence()));
        return new ComponentLabel(index, type, tags, confidence);
    }

    private DocumentMetadata toMetadata(DraftDocument document, LlmMetadata metadata) {
        if (metadata == null) {
            return fallback.enrich(document).metadata();
        }
        DocumentType type;
        try {
            type = metadata.documentType() == null ? DocumentType.OTHER : DocumentType.valueOf(metadata.documentType().trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            type = DocumentType.OTHER;
        }
        String title = metadata.title() != null && !metadata.title().isBlank() ? metadata.title() : document.title();
        return new DocumentMetadata(type, title, metadata.issuer(), metadata.date(), metadata.summary());
    }

    private static ComponentType parseType(String type) {
        if (type == null) {
            return null;
        }
        try {
            return ComponentType.valueOf(type.trim().toUpperCase(Locale.ROOT).replace(' ', '_'));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
