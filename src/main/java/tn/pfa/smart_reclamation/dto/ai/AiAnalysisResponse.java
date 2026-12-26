package tn.pfa.smart_reclamation.dto.ai;

import java.time.LocalDateTime;
import tn.pfa.smart_reclamation.entity.AiAnalysis;
import tn.pfa.smart_reclamation.enums.*;

public record AiAnalysisResponse(Long id, Long reclamationId, AnalysisState state, String provider, String model,
        Category categorySuggestion, Priority prioritySuggestion, String reason, Sentiment sentiment, String summary, java.util.List<String> keywords, Long durationMs, String errorCode,
        LocalDateTime createdAt, LocalDateTime acceptedAt, LocalDateTime generatedAt, java.util.List<String> suggestions, java.util.List<FeedbackResponse> feedback) {
    public static AiAnalysisResponse from(AiAnalysis row) {
        return from(row, java.util.List.of());
    }
    public static AiAnalysisResponse from(AiAnalysis row, java.util.List<FeedbackResponse> feedback) {
        return new AiAnalysisResponse(row.getId(), row.getReclamation().getId(), row.getState(), row.getProvider(),
                row.getModel(), row.getCategorySuggestion(), row.getPrioritySuggestion(), row.getReason(), row.getSentiment(), row.getSummary(),
                row.getKeywords() == null || row.getKeywords().isBlank() ? java.util.List.of() : java.util.List.of(row.getKeywords().split(",")), row.getDurationMs(), row.getErrorCode(), row.getCreatedAt(), row.getAcceptedAt(), row.getGeneratedAt(), row.getSuggestions(), feedback);
    }
}
