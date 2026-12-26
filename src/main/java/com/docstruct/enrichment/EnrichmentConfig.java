package com.docstruct.enrichment;

import com.docstruct.common.DocStructProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

/**
 * Chooses the enricher. With {@code docstruct.enrichment.provider=llm} and a chat model
 * configured (spring.ai.model.chat=openai plus an API key), the LLM enricher is used; otherwise
 * the rule-based one.
 */
@Configuration(proxyBeanMethods = false)
public class EnrichmentConfig {

    private static final Logger log = LoggerFactory.getLogger(EnrichmentConfig.class);

    /** {@code @Primary}: the rule-based enricher is also a DocumentEnricher bean; this one is the one to inject. */
    @Bean
    @Primary
    DocumentEnricher documentEnricher(DocStructProperties properties, RuleBasedEnricher rules,
            ObjectProvider<ChatClient.Builder> chatClientBuilder) {
        if ("llm".equalsIgnoreCase(properties.enrichment().provider())) {
            ChatClient.Builder builder = chatClientBuilder.getIfAvailable();
            if (builder != null) {
                return new LlmEnricher(builder.build(), rules, properties.enrichment().batchSize());
            }
            log.warn("docstruct.enrichment.provider=llm but no chat model is configured; using rule-based enrichment");
        }
        return rules;
    }
}
