package com.docstruct.export;

import static org.assertj.core.api.Assertions.assertThat;

import com.docstruct.common.ComponentType;
import com.docstruct.common.DocumentType;
import com.docstruct.common.ReviewStatus;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class XmlExporterTest {

    @Test
    void writesSectionsComponentsTagsAndTables() {
        ComponentView table = new ComponentView(UUID.randomUUID(), ComponentType.TABLE, "A | B", List.of(List.of("A", "B")), 2, 0.9,
                List.of("topic:kyc"), ReviewStatus.AUTO_ACCEPTED);
        StructuredDocumentView document = new StructuredDocumentView("1.0", UUID.randomUUID(), "c.docx", null,
                DocumentType.REGULATORY_CIRCULAR, "Circular <1> & more", null, null, null, 1, 0.98, "local", "rules",
                List.of(new SectionView(UUID.randomUUID(), 1, "Scope", List.of(table))));

        String xml = new XmlExporter().toXml(document);

        assertThat(xml).contains("<document schemaVersion=\"1.0\"", "type=\"REGULATORY_CIRCULAR\"",
                "<title>Circular &lt;1&gt; &amp; more</title>", "<heading>Scope</heading>",
                "type=\"TABLE\"", "<tag>topic:kyc</tag>", "<row><cell>A</cell><cell>B</cell></row>");
    }
}
