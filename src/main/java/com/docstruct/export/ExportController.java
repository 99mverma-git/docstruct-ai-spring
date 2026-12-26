package com.docstruct.export;

import java.util.UUID;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.json.JsonMapper;

/** Downloads a structured document as a JSON or XML file. */
@RestController
public class ExportController {

    private final DocumentViewService viewService;
    private final XmlExporter xmlExporter;
    private final JsonMapper jsonMapper;

    public ExportController(DocumentViewService viewService, XmlExporter xmlExporter, JsonMapper jsonMapper) {
        this.viewService = viewService;
        this.xmlExporter = xmlExporter;
        this.jsonMapper = jsonMapper;
    }

    /** GET /api/documents/{id}/export?format=json (default) or format=xml */
    @GetMapping("/api/documents/{id}/export")
    ResponseEntity<String> export(@PathVariable UUID id, @RequestParam(defaultValue = "json") String format) {
        StructuredDocumentView document = viewService.load(id);
        boolean xml = "xml".equalsIgnoreCase(format);
        String body = xml ? xmlExporter.toXml(document) : jsonMapper.writer().withDefaultPrettyPrinter().writeValueAsString(document);
        String filename = baseName(document.sourceFile()) + (xml ? ".structured.xml" : ".structured.json");
        return ResponseEntity.ok()
                .contentType(xml ? MediaType.APPLICATION_XML : MediaType.APPLICATION_JSON)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(filename).build().toString())
                .body(body);
    }

    private static String baseName(String filename) {
        int dot = filename.lastIndexOf('.');
        return dot > 0 ? filename.substring(0, dot) : filename;
    }
}
