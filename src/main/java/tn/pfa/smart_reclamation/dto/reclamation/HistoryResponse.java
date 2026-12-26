package tn.pfa.smart_reclamation.dto.reclamation;

import java.time.LocalDateTime;
import tn.pfa.smart_reclamation.enums.EventType;
import tn.pfa.smart_reclamation.enums.Visibility;

public record HistoryResponse(Long id, Long reclamationId, EventType eventType, String oldValue,
        String newValue, LocalDateTime changedAt, String changedByName, String comment, Visibility visibility) {
}
