package com.docstruct.enrichment;

import static org.assertj.core.api.Assertions.assertThat;

import com.docstruct.common.ComponentType;
import com.docstruct.common.DocumentType;
import com.docstruct.structuring.DraftComponent;
import com.docstruct.structuring.DraftDocument;
import com.docstruct.structuring.DraftSection;
import java.util.List;
import org.junit.jupiter.api.Test;

class RuleBasedEnricherTest {

    private final RuleBasedEnricher enricher = new RuleBasedEnricher();

    @Test
    void classifiesComponentsByWording() {
        assertThat(type("\u201cCustomer\u201d means a person who opens an account.")).isEqualTo(ComponentType.DEFINITION);
        assertThat(type("Regulated entities shall verify the identity of every customer.")).isEqualTo(ComponentType.REQUIREMENT);
        assertThat(type("Mutual fund investments are subject to market risks. Past performance is not indicative of future returns."))
                .isEqualTo(ComponentType.DISCLAIMER);
        assertThat(type("Weak monitoring may expose an entity to money laundering risk.")).isEqualTo(ComponentType.RISK_STATEMENT);
        assertThat(type("The fund was launched in 2019.")).isEqualTo(ComponentType.PARAGRAPH);
    }

    @Test
    void lowersConfidenceWhenSeveralCategoriesMatch() {
        ComponentLabel clear = enricher.label(0, paragraph("Regulated entities shall verify the identity of every customer."));
        ComponentLabel mixed = enricher.label(0, paragraph(
                "Disclaimer: this is for information purposes only; entities must not rely on it, and reliance may expose them to risk."));

        assertThat(clear.confidence()).isGreaterThanOrEqualTo(0.6);
        assertThat(mixed.confidence()).isLessThan(0.6);
    }

    @Test
    void addsTopicAmountPercentageAndRegulationTags() {
        ComponentLabel label = enricher.label(0, paragraph(
                "Under SEBI/HO/IMD/2024/101 the expense ratio is capped at 2.25% and KYC is required for amounts above \u20b950,000."));

        assertThat(label.tags()).contains("topic:kyc", "topic:expense-ratio", "percentage:2.25%", "amount:\u20b950,000",
                "regulation:SEBI/HO/IMD/2024/101");
    }

    @Test
    void detectsDocumentMetadata() {
        DraftDocument document = new DraftDocument("Master Direction on KYC",
                List.of(new DraftSection(0, null, List.of(
                        paragraph("Reserve Bank of India circular dated 12 March 2026."),
                        paragraph("This circular explains how banks verify customers. It applies from April. More text follows here.")))),
                1, "");

        DocumentMetadata metadata = enricher.enrich(document).metadata();

        assertThat(metadata.documentType()).isEqualTo(DocumentType.REGULATORY_CIRCULAR);
        assertThat(metadata.issuer()).isEqualTo("Reserve Bank of India");
        assertThat(metadata.date()).isEqualTo("12 March 2026");
        assertThat(metadata.summary()).startsWith("This circular explains how banks verify customers.");
    }

    private ComponentType type(String text) {
        return enricher.label(0, paragraph(text)).type();
    }

    private static DraftComponent paragraph(String text) {
        return new DraftComponent(ComponentType.PARAGRAPH, text, 1, null);
    }
}
