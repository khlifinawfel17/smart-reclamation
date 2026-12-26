package tn.pfa.smart_reclamation.repository;

import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import tn.pfa.smart_reclamation.dto.ai.*;

@Repository
public class AiFeedbackRepository {
    private final JdbcTemplate jdbc;
    public AiFeedbackRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public void save(long author, FeedbackRequest request) {
        jdbc.update("""
                INSERT INTO ai_suggestion_feedback
                    (analysis_id, author_id, suggestion_index, useful, action, comment, adapted_text, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP(6)) AS incoming
                ON DUPLICATE KEY UPDATE useful=incoming.useful, action=incoming.action,
                    comment=incoming.comment, adapted_text=incoming.adapted_text, updated_at=incoming.updated_at
                """,request.analysisId(),author,request.suggestionIndex(),request.useful(),
                request.action()==null ? null : request.action().name(),request.comment(),request.adaptedText());
    }

    public List<FeedbackResponse> list(long analysis) {
        return jdbc.query("""
                SELECT analysis_id, author_id, suggestion_index, useful, action, comment, adapted_text, updated_at
                FROM ai_suggestion_feedback WHERE analysis_id=? ORDER BY suggestion_index, author_id
                """,(row,index) -> new FeedbackResponse(row.getLong("analysis_id"),row.getLong("author_id"),
                row.getInt("suggestion_index"),row.getObject("useful",Boolean.class),row.getString("action"),
                row.getString("comment"),row.getString("adapted_text"),row.getTimestamp("updated_at").toLocalDateTime()),analysis);
    }
}
