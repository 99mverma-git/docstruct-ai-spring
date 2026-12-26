package com.docstruct.storage;

import com.docstruct.common.ComponentType;
import com.docstruct.common.DocStructProperties;
import com.docstruct.common.NotFoundException;
import com.docstruct.common.TextUtils;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * Content reuse: finds components in other documents that say the same thing, for example the
 * same disclaimer appearing in many factsheets.
 *
 * <p>Two ways, chosen automatically:
 * <ul>
 *   <li><b>Embeddings (pgvector):</b> when an embedding model is configured, each component's
 *       meaning is stored as a vector and compared with cosine distance ({@code <=>}). This finds
 *       components with the same meaning even when the wording differs.</li>
 *   <li><b>Text similarity (pg_trgm):</b> otherwise, PostgreSQL compares the text by shared
 *       three-letter fragments. No AI needed; finds near-identical wording.</li>
 * </ul>
 */
@Service
public class SimilarComponentService {

    private static final Logger log = LoggerFactory.getLogger(SimilarComponentService.class);
    private static final int LIMIT = 5;
    private static final double MIN_TEXT_SIMILARITY = 0.3;

    private final JdbcTemplate jdbc;
    private final ObjectProvider<EmbeddingModel> embeddingModel;
    private final boolean embeddingsEnabled;

    public SimilarComponentService(JdbcTemplate jdbc, ObjectProvider<EmbeddingModel> embeddingModel, DocStructProperties properties) {
        this.jdbc = jdbc;
        this.embeddingModel = embeddingModel;
        this.embeddingsEnabled = properties.embeddings().enabled();
    }

    /** True when embeddings are switched on and an embedding model bean exists. */
    public boolean embeddingsActive() {
        return embeddingsEnabled && embeddingModel.getIfAvailable() != null;
    }

    /** Computes and stores embeddings for the given components. Failures are logged, not thrown. */
    public void storeEmbeddings(List<ComponentEntity> components) {
        EmbeddingModel model = embeddingsEnabled ? embeddingModel.getIfAvailable() : null;
        if (model == null) {
            return;
        }
        for (ComponentEntity component : components) {
            try {
                float[] vector = model.embed(TextUtils.truncate(component.getContent(), 4000));
                jdbc.update("UPDATE components SET embedding = CAST(? AS vector) WHERE id = ?", toVectorLiteral(vector), component.getId());
            } catch (RuntimeException e) {
                log.warn("Could not store embedding for component {}: {}", component.getId(), e.getMessage());
            }
        }
    }

    public List<SimilarComponent> findSimilar(UUID componentId) {
        List<Boolean> hasEmbedding = jdbc.queryForList(
                "SELECT embedding IS NOT NULL FROM components WHERE id = ?", Boolean.class, componentId);
        if (hasEmbedding.isEmpty()) {
            throw new NotFoundException("Component " + componentId + " not found");
        }
        if (Boolean.TRUE.equals(hasEmbedding.get(0))) {
            return byEmbedding(componentId);
        }
        return byText(componentId);
    }

    private List<SimilarComponent> byEmbedding(UUID componentId) {
        String sql = """
                SELECT c.id, c.document_id, d.title, d.original_filename, c.type, c.content,
                       1 - (c.embedding <=> src.embedding) AS score
                FROM components c
                JOIN documents d ON d.id = c.document_id
                JOIN components src ON src.id = ?
                WHERE c.document_id <> src.document_id AND c.embedding IS NOT NULL
                ORDER BY c.embedding <=> src.embedding
                LIMIT ?
                """;
        return jdbc.query(sql, (rs, i) -> row(rs, "embedding"), componentId, LIMIT);
    }

    private List<SimilarComponent> byText(UUID componentId) {
        String sql = """
                SELECT c.id, c.document_id, d.title, d.original_filename, c.type, c.content,
                       similarity(c.content, src.content) AS score
                FROM components c
                JOIN documents d ON d.id = c.document_id
                JOIN components src ON src.id = ?
                WHERE c.document_id <> src.document_id AND similarity(c.content, src.content) >= ?
                ORDER BY score DESC
                LIMIT ?
                """;
        return jdbc.query(sql, (rs, i) -> row(rs, "text"), componentId, MIN_TEXT_SIMILARITY, LIMIT);
    }

    private static SimilarComponent row(java.sql.ResultSet rs, String method) throws java.sql.SQLException {
        String title = rs.getString("title") != null ? rs.getString("title") : rs.getString("original_filename");
        return new SimilarComponent(
                rs.getObject("id", UUID.class),
                rs.getObject("document_id", UUID.class),
                title,
                ComponentType.valueOf(rs.getString("type")),
                TextUtils.truncate(rs.getString("content"), 300),
                Math.round(rs.getDouble("score") * 1000) / 1000.0,
                method);
    }

    private static String toVectorLiteral(float[] vector) {
        StringBuilder literal = new StringBuilder("[");
        for (int i = 0; i < vector.length; i++) {
            if (i > 0) {
                literal.append(',');
            }
            literal.append(vector[i]);
        }
        return literal.append(']').toString();
    }
}
