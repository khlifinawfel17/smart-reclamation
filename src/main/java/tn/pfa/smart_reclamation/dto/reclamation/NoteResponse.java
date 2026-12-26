package tn.pfa.smart_reclamation.dto.reclamation;

import java.time.LocalDateTime;
import tn.pfa.smart_reclamation.enums.Visibility;

public record NoteResponse(Long id, Long reclamationId, String content, Visibility visibility,
        LocalDateTime createdAt, String authorName) {
}
