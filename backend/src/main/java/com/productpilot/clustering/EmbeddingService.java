package com.productpilot.clustering;

import com.productpilot.ai.AnalysisService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

@Service
public class EmbeddingService {
    private final JdbcTemplate jdbc;
    private final AnalysisService analysis;

    public EmbeddingService(JdbcTemplate jdbc, AnalysisService analysis) {
        this.jdbc = jdbc;
        this.analysis = analysis;
    }

    public void upsert(UUID workspaceId, UUID feedbackId, String text) {
        var embedding = analysis.embed(text);
        float[] vector = embedding.vector();
        String model = embedding.model();
        String literal = FeatureHasher.toLiteral(vector);
        String hash = sha256(text);
        Timestamp now = Timestamp.from(Instant.now());
        int updated = jdbc.update("""
                UPDATE feedback_embeddings
                   SET model = ?, content_hash = ?, embedding = CAST(? AS vector), created_at = ?
                 WHERE feedback_id = ?
                """, model, hash, literal, now, feedbackId);
        if (updated == 0) {
            jdbc.update("""
                    INSERT INTO feedback_embeddings (id, feedback_id, workspace_id, model, content_hash, embedding, created_at)
                    VALUES (?, ?, ?, ?, ?, CAST(? AS vector), ?)
                    """, UUID.randomUUID(), feedbackId, workspaceId, model, hash, literal, now);
        }
    }

    public List<Neighbor> nearest(UUID workspaceId, UUID feedbackId, int limit) {
        String model = jdbc.query("SELECT model FROM feedback_embeddings WHERE feedback_id = ?",
                (rs, row) -> rs.getString(1), feedbackId).stream().findFirst().orElse(null);
        if (model == null) return List.of();
        float[] vector = loadVector(feedbackId);
        if (vector == null) {
            return List.of();
        }
        String literal = FeatureHasher.toLiteral(vector);
        return jdbc.query("""
                SELECT feedback_id, 1 - (embedding <=> CAST(? AS vector)) AS score
                  FROM feedback_embeddings
                 WHERE workspace_id = ? AND feedback_id <> ? AND model = ?
                 ORDER BY embedding <=> CAST(? AS vector)
                 LIMIT ?
                """, (rs, row) -> new Neighbor(rs.getObject("feedback_id", UUID.class), rs.getDouble("score")),
                literal, workspaceId, feedbackId, model, literal, limit);
    }

    public List<StoredVector> loadAll(UUID workspaceId) {
        return jdbc.query("""
                SELECT feedback_id, model, embedding::text
                  FROM feedback_embeddings
                 WHERE workspace_id = ?
                """, (rs, row) -> new StoredVector(rs.getObject("feedback_id", UUID.class), rs.getString("model"),
                FeatureHasher.fromLiteral(rs.getString(3))), workspaceId);
    }

    private float[] loadVector(UUID feedbackId) {
        List<float[]> rows = jdbc.query("SELECT embedding::text FROM feedback_embeddings WHERE feedback_id = ?",
                (rs, row) -> FeatureHasher.fromLiteral(rs.getString(1)), feedbackId);
        return rows.isEmpty() ? null : rows.get(0);
    }

    private static String sha256(String text) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    public record Neighbor(UUID feedbackId, double score) {}
    public record StoredVector(UUID feedbackId, String model, float[] vector) {}
}
