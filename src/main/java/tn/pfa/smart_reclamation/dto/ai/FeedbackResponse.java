package tn.pfa.smart_reclamation.dto.ai;

import java.time.LocalDateTime;

public record FeedbackResponse(long analysisId, long authorId, int suggestionIndex, Boolean useful,
        String action, String comment, String adaptedText, LocalDateTime updatedAt) {}
