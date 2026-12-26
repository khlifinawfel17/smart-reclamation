package tn.pfa.smart_reclamation.service;

import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;
import org.springframework.security.access.prepost.PreAuthorize;
import tn.pfa.smart_reclamation.security.RolePolicy;
import org.springframework.transaction.annotation.Transactional;
import tn.pfa.smart_reclamation.dto.reclamation.HistoryResponse;
import tn.pfa.smart_reclamation.entity.ReclamationHistory;
import tn.pfa.smart_reclamation.enums.EventType;
import tn.pfa.smart_reclamation.enums.Role;
import tn.pfa.smart_reclamation.enums.Visibility;
import tn.pfa.smart_reclamation.exception.ResourceNotFoundException;
import tn.pfa.smart_reclamation.repository.ReclamationHistoryRepository;
import tn.pfa.smart_reclamation.repository.ReclamationRepository;
import tn.pfa.smart_reclamation.security.ReclamationAccess;
import tn.pfa.smart_reclamation.security.StaffAuthorizationService;

@Service
public class ReclamationHistoryService {
    private static final Pattern LEGACY_ASSIGNEE = Pattern.compile(" \\(id ([0-9]+)\\)$");
    private static final Pattern LEGACY_PREVIOUS = Pattern.compile(" \\(id ([0-9]+)\\) vers ");

    private final ReclamationRepository claims;
    private final ReclamationHistoryRepository history;
    private final StaffAuthorizationService users;
    private final ReclamationAccess access;

    public ReclamationHistoryService(ReclamationRepository claims, ReclamationHistoryRepository history,
            StaffAuthorizationService users, ReclamationAccess access) {
        this.claims = claims;
        this.history = history;
        this.users = users;
        this.access = access;
    }

    @Transactional(readOnly = true)
    @PreAuthorize(RolePolicy.ACCOUNT)
    public List<HistoryResponse> list(Long id, String username) {
        var actor = users.requireActiveUser(username);
        var claim = claims.findById(id).orElseThrow(() -> new ResourceNotFoundException("Réclamation", id));
        access.check(actor, claim);
        boolean client = actor.getRole() == Role.CLIENT;
        return history.findByReclamationIdOrderByChangedAtAscIdAsc(id).stream()
                .map(row -> toResponse(row, client))
                .filter(event -> !client || event.visibility() == Visibility.PUBLIC)
                .toList();
    }

    private HistoryResponse toResponse(ReclamationHistory row, boolean client) {
        EventType type = eventType(row);
        boolean statusEvent = type == EventType.CREATED || type == EventType.STATUS_CHANGED;
        Visibility visibility = statusEvent || type == EventType.PUBLIC_COMMENT_ADDED ? Visibility.PUBLIC : Visibility.INTERNAL;
        String oldValue = statusEvent ? Objects.toString(row.getOldStatus(), null)
                : Objects.toString(row.getPreviousEmployeeId(), null);
        String newValue = statusEvent ? row.getNewStatus().name() : Objects.toString(row.getNextEmployeeId(), null);
        if (row.getEventType() == null && (type == EventType.ASSIGNED || type == EventType.REASSIGNED)) {
            newValue = legacyEmployeeId(LEGACY_ASSIGNEE, row.getComment());
            if (type == EventType.REASSIGNED) oldValue = legacyEmployeeId(LEGACY_PREVIOUS, row.getComment());
        }
        if (type == EventType.AI_REVIEWED) {
            oldValue = row.getOldValue();
            newValue = row.getNewValue();
        }
        if (row.getNoteId() != null) newValue = row.getNoteId().toString();
        String comment = !client || row.isCommentVisibleToClient() ? row.getComment() : null;
        return new HistoryResponse(row.getId(), row.getReclamation().getId(), type, oldValue, newValue,
                row.getChangedAt(), row.getChangedBy().getFullName(), comment, visibility);
    }

    private String legacyEmployeeId(Pattern pattern, String description) {
        var match = pattern.matcher(description);
        return match.find() ? match.group(1) : null;
    }

    // Anciennes lignes des Tasks 9 à 12. Les descriptions non reconnues restent internes.
    private EventType eventType(ReclamationHistory row) {
        if (row.getEventType() != null) return row.getEventType();
        if (row.getOldStatus() == null) return EventType.CREATED;
        if (row.getOldStatus() != row.getNewStatus()) return EventType.STATUS_CHANGED;
        String comment = Objects.toString(row.getComment(), "");
        if (comment.startsWith("Affectation à ")) return EventType.ASSIGNED;
        if (comment.startsWith("Réaffectation de ")) return EventType.REASSIGNED;
        return EventType.LEGACY;
    }
}
