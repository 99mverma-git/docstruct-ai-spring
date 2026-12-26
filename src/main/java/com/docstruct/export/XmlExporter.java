package com.docstruct.export;

import java.io.StringWriter;
import java.util.List;
import javax.xml.stream.XMLOutputFactory;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamWriter;
import org.springframework.stereotype.Component;

/**
 * Writes a structured document as XML, the format structured-content platforms usually store.
 * Uses the JDK's built-in StAX writer, so no extra library is needed.
 *
 * <pre>{@code
 * <document schemaVersion="1.0" id="..." type="REGULATORY_CIRCULAR">
 *   <title>...</title>
 *   <section level="1" id="...">
 *     <heading>...</heading>
 *     <component id="..." type="REQUIREMENT" page="2" confidence="0.75" review="AUTO_ACCEPTED">
 *       <tags><tag>topic:kyc</tag></tags>
 *       <content>...</content>
 *     </component>
 *   </section>
 * </document>
 * }</pre>
 */
@Component
public class XmlExporter {

    public String toXml(StructuredDocumentView document) {
        StringWriter out = new StringWriter();
        try {
            XMLStreamWriter xml = XMLOutputFactory.newInstance().createXMLStreamWriter(out);
            xml.writeStartDocument("UTF-8", "1.0");
            xml.writeStartElement("document");
            xml.writeAttribute("schemaVersion", document.schemaVersion());
            xml.writeAttribute("id", String.valueOf(document.documentId()));
            attribute(xml, "type", document.documentType());
            attribute(xml, "status", document.status());
            attribute(xml, "pageCount", document.pageCount());
            attribute(xml, "textCoverage", document.textCoverage());

            element(xml, "sourceFile", document.sourceFile());
            element(xml, "title", document.title());
            element(xml, "issuer", document.issuer());
            element(xml, "date", document.date());
            element(xml, "summary", document.summary());

            for (SectionView section : document.sections()) {
                xml.writeStartElement("section");
                xml.writeAttribute("id", String.valueOf(section.id()));
                xml.writeAttribute("level", String.valueOf(section.level()));
                element(xml, "heading", section.heading());
                for (ComponentView component : section.components()) {
                    writeComponent(xml, component);
                }
                xml.writeEndElement();
            }
            xml.writeEndElement();
            xml.writeEndDocument();
            xml.close();
        } catch (XMLStreamException e) {
            throw new IllegalStateException("Could not write XML", e);
        }
        return out.toString();
    }

    private void writeComponent(XMLStreamWriter xml, ComponentView component) throws XMLStreamException {
        xml.writeStartElement("component");
        xml.writeAttribute("id", String.valueOf(component.id()));
        xml.writeAttribute("type", component.type().name());
        attribute(xml, "page", component.page());
        xml.writeAttribute("confidence", String.valueOf(component.confidence()));
        xml.writeAttribute("review", component.reviewStatus().name());
        if (!component.tags().isEmpty()) {
            xml.writeStartElement("tags");
            for (String tag : component.tags()) {
                element(xml, "tag", tag);
            }
            xml.writeEndElement();
        }
        if (component.tableRows() != null) {
            xml.writeStartElement("table");
            for (List<String> row : component.tableRows()) {
                xml.writeStartElement("row");
                for (String cell : row) {
                    element(xml, "cell", cell);
                }
                xml.writeEndElement();
            }
            xml.writeEndElement();
        }
        element(xml, "content", component.content());
        xml.writeEndElement();
    }

    private static void attribute(XMLStreamWriter xml, String name, Object value) throws XMLStreamException {
        if (value != null) {
            xml.writeAttribute(name, String.valueOf(value));
        }
    }

    private static void element(XMLStreamWriter xml, String name, String text) throws XMLStreamException {
        if (text == null) {
            return;
        }
        xml.writeStartElement(name);
        xml.writeCharacters(text);
        xml.writeEndElement();
    }
}
