package tn.pfa.smart_reclamation.service;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.security.access.prepost.PreAuthorize;
import tn.pfa.smart_reclamation.security.RolePolicy;
import org.springframework.transaction.annotation.Transactional;

import tn.pfa.smart_reclamation.dto.reclamation.ChangeReclamationStatusRequest;
import tn.pfa.smart_reclamation.dto.reclamation.ReclamationResponse;
import tn.pfa.smart_reclamation.entity.AppUser;
import tn.pfa.smart_reclamation.entity.Reclamation;
import tn.pfa.smart_reclamation.entity.ReclamationHistory;
import tn.pfa.smart_reclamation.enums.EventType;
import tn.pfa.smart_reclamation.enums.ReclamationStatus;
import tn.pfa.smart_reclamation.security.ReclamationAccess;
import tn.pfa.smart_reclamation.exception.BusinessException;
import tn.pfa.smart_reclamation.exception.ResourceNotFoundException;
import tn.pfa.smart_reclamation.repository.ReclamationHistoryRepository;
import tn.pfa.smart_reclamation.repository.ReclamationRepository;
import tn.pfa.smart_reclamation.security.StaffAuthorizationService;

@Service
public class ReclamationStatusService {

    private static final Map<ReclamationStatus, Set<ReclamationStatus>> ALLOWED_TRANSITIONS = Map.of(
            ReclamationStatus.NEW, EnumSet.of(ReclamationStatus.IN_PROGRESS, ReclamationStatus.REJECTED),
            ReclamationStatus.IN_PROGRESS, EnumSet.of(
                    ReclamationStatus.WAITING, ReclamationStatus.RESOLVED, ReclamationStatus.REJECTED),
            ReclamationStatus.WAITING, EnumSet.of(ReclamationStatus.IN_PROGRESS),
            ReclamationStatus.RESOLVED, EnumSet.of(ReclamationStatus.CLOSED),
            ReclamationStatus.REJECTED, EnumSet.of(ReclamationStatus.CLOSED),
            ReclamationStatus.CLOSED, EnumSet.noneOf(ReclamationStatus.class));

    private final ReclamationRepository reclamationRepository;
    private final ReclamationHistoryRepository historyRepository;
    private final StaffAuthorizationService authorizationService;
    private final ReclamationAccess access;

    public ReclamationStatusService(ReclamationRepository reclamationRepository,
                                    ReclamationHistoryRepository historyRepository,
                                    StaffAuthorizationService authorizationService, ReclamationAccess access) {
        this.access = access;
        this.reclamationRepository = reclamationRepository;
        this.historyRepository = historyRepository;
        this.authorizationService = authorizationService;
    }

    @Transactional
    @PreAuthorize(RolePolicy.STAFF)
    public ReclamationResponse changeStatus(Long reclamationId,
                                            String username,
                                            ChangeReclamationStatusRequest request) {
        AppUser actor = authorizationService.requireStatusManager(username);
        Reclamation reclamation = reclamationRepository.findForUpdate(reclamationId)
                .orElseThrow(() -> new ResourceNotFoundException("Réclamation", reclamationId));
        access.check(actor, reclamation);

        ReclamationStatus oldStatus = reclamation.getStatus();
        if (request.expectedStatus() != null && request.expectedStatus() != oldStatus) {
            throw new BusinessException("Le statut a changé. Vérifiez le dossier actualisé.");
        }
        ReclamationStatus newStatus = request.status();
        if (!ALLOWED_TRANSITIONS.get(oldStatus).contains(newStatus)) {
            throw new BusinessException("Transition de statut interdite : " + oldStatus + " vers " + newStatus + ".");
        }

        reclamation.setStatus(newStatus);
        Reclamation saved = reclamationRepository.saveAndFlush(reclamation);

        ReclamationHistory history = new ReclamationHistory();
        history.setReclamation(saved);
        history.setEventType(EventType.STATUS_CHANGED);
        history.setOldStatus(oldStatus);
        history.setNewStatus(newStatus);
        history.setChangedBy(actor);
        history.setComment(normalizeComment(request.comment()));
        // Les commentaires de traitement restent internes par défaut.
        history.setCommentVisibleToClient(false);
        historyRepository.saveAndFlush(history);

        return ReclamationResponse.from(saved, true);
    }

    private String normalizeComment(String comment) {
        if (comment == null || comment.isBlank()) {
            return null;
        }
        return comment.trim();
    }
}
