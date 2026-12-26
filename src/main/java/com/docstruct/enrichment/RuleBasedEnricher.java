package com.docstruct.enrichment;

import com.docstruct.common.ComponentType;
import com.docstruct.common.DocumentType;
import com.docstruct.common.TextUtils;
import com.docstruct.structuring.DraftComponent;
import com.docstruct.structuring.DraftDocument;
import com.docstruct.structuring.DraftSection;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * Enrichment with keyword and pattern rules. Free, offline and explainable; used by default and
 * as the fallback when the LLM is unavailable.
 *
 * <p>Confidence is how sure the rules are: a paragraph that matches exactly one category is
 * fairly certain; one that matches two different categories (say both "disclaimer" and
 * "requirement") is ambiguous and gets a low score, so a human reviews it.
 */
@Component
public class RuleBasedEnricher implements DocumentEnricher {

    private static final int MAX_TAGS = 8;

    private static final List<String> DISCLAIMER_PHRASES = List.of(
            "disclaimer", "past performance", "not indicative of future", "subject to market risk",
            "read all scheme related documents", "does not guarantee", "no guarantee", "for information purposes only",
            "not an offer", "investors are advised");
    private static final Pattern DEFINITION = Pattern.compile("[\"“']?[\\p{L}\\s-]{2,60}[\"”']?\\s+(means|shall mean|refers to|is defined as|includes)\\b",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern REQUIREMENT = Pattern.compile("\\b(shall|must|are required to|is required to|should ensure|are directed to|is mandatory)\\b",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern RISK = Pattern.compile("\\brisks?\\b.*\\b(may|could|might|exposure|loss|adverse)\\b|\\b(may|could)\\b.*\\brisks?\\b",
            Pattern.CASE_INSENSITIVE);

    private static final Pattern REGULATION_REF = Pattern.compile("\\b(?:RBI|SEBI|IRDAI|PFRDA)/[A-Z0-9/().\\-]+[A-Z0-9]", Pattern.CASE_INSENSITIVE);
    private static final Pattern SECTION_REF = Pattern.compile("\\b(?:Section|Regulation|Clause|Para(?:graph)?)\\s+\\d+[A-Z]?(?:\\(\\d+\\))?", Pattern.CASE_INSENSITIVE);
    private static final Pattern AMOUNT = Pattern.compile("(?:₹|Rs\\.?|INR)\\s?\\d[\\d,]*(?:\\.\\d+)?(?:\\s?(?:crore|lakh|million|billion))?", Pattern.CASE_INSENSITIVE);
    private static final Pattern PERCENT = Pattern.compile("\\b\\d+(?:\\.\\d+)?\\s?%");
    private static final Pattern DATE = Pattern.compile(
            "\\b(\\d{1,2}(?:st|nd|rd|th)?\\s+(?:January|February|March|April|May|June|July|August|September|October|November|December),?\\s+\\d{4}"
                    + "|(?:January|February|March|April|May|June|July|August|September|October|November|December)\\s+\\d{1,2},\\s+\\d{4}"
                    + "|\\d{1,2}[/-]\\d{1,2}[/-]\\d{4})\\b");
    /** Known Indian financial regulators, matched first. */
    private static final Pattern REGULATOR = Pattern.compile(
            "\\b(Reserve Bank of India|Securities and Exchange Board of India|Insurance Regulatory and Development Authority of India"
                    + "|Pension Fund Regulatory and Development Authority)\\b");
    /** Otherwise capitalised words ending in Limited, Bank, Mutual Fund ... on one line (spaces only, no line breaks). */
    private static final Pattern ORGANISATION = Pattern.compile(
            "\\b([A-Z][\\p{L}&.]*(?: [A-Z][\\p{L}&.]*){0,7} (?:Limited|Ltd\\.?|Asset Management Company|Mutual Fund|Bank|Authority))\\b");

    /** Keyword → topic tag. Lower-case keywords matched against lower-case text. */
    private static final Map<String, String> TOPICS = new LinkedHashMap<>();

    static {
        TOPICS.put("kyc", "kyc");
        TOPICS.put("know your customer", "kyc");
        TOPICS.put("anti-money laundering", "aml");
        TOPICS.put("money laundering", "aml");
        TOPICS.put("net asset value", "nav");
        TOPICS.put("nav", "nav");
        TOPICS.put("expense ratio", "expense-ratio");
        TOPICS.put("interest rate", "interest-rate");
        TOPICS.put("capital adequacy", "capital-adequacy");
        TOPICS.put("digital lending", "digital-lending");
        TOPICS.put("fraud", "fraud");
        TOPICS.put("cyber", "cyber-security");
        TOPICS.put("grievance", "grievance-redressal");
        TOPICS.put("complaint", "grievance-redressal");
        TOPICS.put("disclosure", "disclosure");
        TOPICS.put("portfolio", "portfolio");
        TOPICS.put("benchmark", "benchmark");
        TOPICS.put("loan", "lending");
        TOPICS.put("credit", "credit");
        TOPICS.put("deposit", "deposits");
        TOPICS.put("audit", "audit");
        TOPICS.put("revenue", "financials");
        TOPICS.put("profit", "financials");
    }

    @Override
    public EnrichmentResult enrich(DraftDocument document) {
        List<DraftComponent> components = document.allComponents();
        List<ComponentLabel> labels = new ArrayList<>();
        for (int i = 0; i < components.size(); i++) {
            labels.add(label(i, components.get(i)));
        }
        return new EnrichmentResult(metadata(document), labels, "rules");
    }

    /** Classifies and tags one component. Also used by the LLM enricher for components it skipped. */
    public ComponentLabel label(int index, DraftComponent component) {
        String text = component.content();
        String lower = text.toLowerCase(Locale.ROOT);
        List<String> tags = tags(text, lower);

        if (component.type() == ComponentType.TABLE || component.type() == ComponentType.LIST) {
            return new ComponentLabel(index, component.type(), tags, 0.9);
        }

        Set<ComponentType> matches = new LinkedHashSet<>();
        if (DISCLAIMER_PHRASES.stream().anyMatch(lower::contains)) {
            matches.add(ComponentType.DISCLAIMER);
        }
        if (text.length() < 500 && DEFINITION.matcher(text).lookingAt()) {
            matches.add(ComponentType.DEFINITION);
        }
        if (REQUIREMENT.matcher(text).find()) {
            matches.add(ComponentType.REQUIREMENT);
        }
        if (RISK.matcher(text).find()) {
            matches.add(ComponentType.RISK_STATEMENT);
        }

        if (matches.isEmpty()) {
            ComponentType type = component.type() == ComponentType.NOTE ? ComponentType.NOTE : ComponentType.PARAGRAPH;
            return new ComponentLabel(index, type, tags, 0.85);
        }
        // Disclaimers often also contain "risk" or "should"; the disclaimer wording wins.
        if (matches.contains(ComponentType.DISCLAIMER)) {
            double confidence = matches.size() > 2 ? 0.55 : 0.8;
            return new ComponentLabel(index, ComponentType.DISCLAIMER, tags, confidence);
        }
        if (matches.size() == 1) {
            return new ComponentLabel(index, matches.iterator().next(), tags, 0.75);
        }
        // Several different categories matched: keep the first but ask a human.
        return new ComponentLabel(index, matches.iterator().next(), tags, 0.5);
    }

    private List<String> tags(String text, String lower) {
        Set<String> tags = new LinkedHashSet<>();
        TOPICS.forEach((keyword, topic) -> {
            if (Pattern.compile("\\b" + Pattern.quote(keyword) + "\\b").matcher(lower).find()) {
                tags.add("topic:" + topic);
            }
        });
        addMatches(tags, "regulation:", REGULATION_REF.matcher(text));
        addMatches(tags, "reference:", SECTION_REF.matcher(text));
        addMatches(tags, "amount:", AMOUNT.matcher(text));
        addMatches(tags, "percentage:", PERCENT.matcher(text));
        addMatches(tags, "date:", DATE.matcher(text));
        return tags.stream().limit(MAX_TAGS).toList();
    }

    private void addMatches(Set<String> tags, String prefix, Matcher matcher) {
        while (matcher.find() && tags.size() < MAX_TAGS) {
            tags.add(prefix + matcher.group().trim().replaceAll("\\s+", " "));
        }
    }

    private DocumentMetadata metadata(DraftDocument document) {
        String head = headText(document, 3000);
        String lowerHead = head.toLowerCase(Locale.ROOT);

        DocumentType type = DocumentType.OTHER;
        if (containsAny(lowerHead, "circular", "master direction", "notification", "directions, 20")) {
            type = DocumentType.REGULATORY_CIRCULAR;
        } else if (containsAny(lowerHead, "factsheet", "fact sheet", "fund manager", "assets under management", "net asset value")) {
            type = DocumentType.FUND_FACTSHEET;
        } else if (containsAny(lowerHead, "annual report", "directors' report", "directors’ report", "balance sheet")) {
            type = DocumentType.ANNUAL_REPORT;
        } else if (lowerHead.contains("policy")) {
            type = DocumentType.POLICY_DOCUMENT;
        }

        Matcher date = DATE.matcher(head);
        return new DocumentMetadata(
                type,
                document.title(),
                issuer(head),
                date.find() ? date.group(1) : null,
                summary(document));
    }

    private static String issuer(String text) {
        Matcher regulator = REGULATOR.matcher(text);
        if (regulator.find()) {
            return regulator.group(1);
        }
        Matcher organisation = ORGANISATION.matcher(text);
        return organisation.find() ? organisation.group(1).trim() : null;
    }

    /** The first two sentences of the first real paragraph, at most 300 characters. */
    private String summary(DraftDocument document) {
        for (DraftSection section : document.sections()) {
            for (DraftComponent component : section.components()) {
                if (component.type() == ComponentType.PARAGRAPH && component.content().length() > 60) {
                    String[] sentences = component.content().split("(?<=[.!?])\\s+");
                    String text = sentences.length > 1 ? sentences[0] + " " + sentences[1] : sentences[0];
                    return TextUtils.truncate(text, 300);
                }
            }
        }
        return null;
    }

    private String headText(DraftDocument document, int max) {
        StringBuilder text = new StringBuilder(document.title() == null ? "" : document.title()).append('\n');
        for (DraftSection section : document.sections()) {
            if (section.heading() != null) {
                text.append(section.heading()).append('\n');
            }
            for (DraftComponent component : section.components()) {
                text.append(component.content()).append('\n');
                if (text.length() > max) {
                    return text.toString();
                }
            }
        }
        return text.toString();
    }

    private static boolean containsAny(String text, String... phrases) {
        for (String phrase : phrases) {
            if (text.contains(phrase)) {
                return true;
            }
        }
        return false;
    }
}
