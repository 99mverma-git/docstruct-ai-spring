package com.docstruct.extraction;

import com.azure.ai.documentintelligence.DocumentIntelligenceClientBuilder;
import com.azure.core.credential.KeyCredential;
import com.docstruct.common.DocStructProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;

/**
 * Chooses the extractor from {@code docstruct.extraction.provider}: "azure" uses Azure AI
 * Document Intelligence (needs an endpoint and key), anything else uses the local extractor.
 */
@Configuration(proxyBeanMethods = false)
public class ExtractionConfig {

    @Bean
    DocumentExtractor documentExtractor(DocStructProperties properties) {
        DocStructProperties.Extraction extraction = properties.extraction();
        if ("azure".equalsIgnoreCase(extraction.provider())) {
            DocStructProperties.Azure azure = extraction.azure();
            if (!StringUtils.hasText(azure.endpoint()) || !StringUtils.hasText(azure.key())) {
                throw new IllegalStateException(
                        "docstruct.extraction.provider=azure needs AZURE_DOCUMENT_INTELLIGENCE_ENDPOINT and AZURE_DOCUMENT_INTELLIGENCE_KEY");
            }
            var client = new DocumentIntelligenceClientBuilder()
                    .endpoint(azure.endpoint())
                    .credential(new KeyCredential(azure.key()))
                    .buildClient();
            return new AzureDocumentExtractor(client, azure.model());
        }
        return new LocalDocumentExtractor();
    }
}
