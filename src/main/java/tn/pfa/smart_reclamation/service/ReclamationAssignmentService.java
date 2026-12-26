package tn.pfa.smart_reclamation.service;

import java.util.List;
import tn.pfa.smart_reclamation.exception.BusinessException;
import tn.pfa.smart_reclamation.enums.ReclamationStatus;

import org.springframework.stereotype.Service;
import org.springframework.security.access.prepost.PreAuthorize;
import tn.pfa.smart_reclamation.security.RolePolicy;
import org.springframework.transaction.annotation.Transactional;

import tn.pfa.smart_reclamation.dto.reclamation.AssignReclamationRequest;
import tn.pfa.smart_reclamation.dto.reclamation.ReclamationResponse;
import tn.pfa.smart_reclamation.entity.AppUser;
import tn.pfa.smart_reclamation.entity.Reclamation;
import tn.pfa.smart_reclamation.entity.ReclamationHistory;
import tn.pfa.smart_reclamation.enums.EventType;
import tn.pfa.smart_reclamation.enums.Role;
import tn.pfa.smart_reclamation.exception.AccountDisabledException;
import tn.pfa.smart_reclamation.exception.AuthorizationFailedException;
import tn.pfa.smart_reclamation.exception.ResourceNotFoundException;
import tn.pfa.smart_reclamation.repository.AppUserRepository;
import tn.pfa.smart_reclamation.repository.ReclamationHistoryRepository;
import tn.pfa.smart_reclamation.repository.ReclamationRepository;
import tn.pfa.smart_reclamation.security.StaffAuthorizationService;

@Service
public class ReclamationAssignmentService {

    private final ReclamationRepository reclamationRepository;
    private final AppUserRepository appUserRepository;
    private final ReclamationHistoryRepository historyRepository;
    private final StaffAuthorizationService authorizationService;

    public ReclamationAssignmentService(ReclamationRepository reclamationRepository,
                                        AppUserRepository appUserRepository,
                                        ReclamationHistoryRepository historyRepository,
                                        StaffAuthorizationService authorizationService) {
        this.reclamationRepository = reclamationRepository;
        this.appUserRepository = appUserRepository;
        this.historyRepository = historyRepository;
        this.authorizationService = authorizationService;
    }

    @Transactional
    @PreAuthorize(RolePolicy.ADMIN)
    public ReclamationResponse assign(Long reclamationId, String username,
                                      AssignReclamationRequest request) {
        AppUser admin = authorizationService.requireAdmin(username);
        // Les anciens clients n’envoient pas la référence du responsable affiché.
        long expected = request.expectedEmployeeId() != null ? request.expectedEmployeeId()
                : reclamationRepository.currentAssignee(reclamationId).orElse(0L);
        Reclamation reclamation = reclamationRepository.findForUpdate(reclamationId)
                .orElseThrow(() -> new ResourceNotFoundException("Réclamation", reclamationId));
        AppUser employee = appUserRepository.findForUpdate(request.employeeId())
                .orElseThrow(() -> new ResourceNotFoundException("Utilisateur", request.employeeId()));

        if (employee.getRole() != Role.EMPLOYEE) {
            throw new AuthorizationFailedException("La réclamation doit être affectée à un compte employé.");
        }
        if (!employee.isEnabled()) {
            throw new AccountDisabledException("La réclamation ne peut pas être affectée à un employé désactivé.");
        }

        AppUser previousEmployee = reclamation.getAssignedEmployee();
        if (reclamation.getStatus() == ReclamationStatus.CLOSED) {
            throw new BusinessException("Ce dossier est clôturé.");
        }
        long currentId = previousEmployee == null ? 0L : previousEmployee.getId();
        if (expected != currentId) {
            throw new BusinessException("Affectation modifiée. Actualisez le dossier.");
        }
        if (previousEmployee != null && previousEmployee.getId().equals(employee.getId())) {
            return ReclamationResponse.from(reclamation, true);
        }

        reclamation.setAssignedEmployee(employee);
        Reclamation saved = reclamationRepository.saveAndFlush(reclamation);

        ReclamationHistory history = new ReclamationHistory();
        history.setReclamation(saved);
        history.setEventType(previousEmployee == null ? EventType.ASSIGNED : EventType.REASSIGNED);
        history.setPreviousEmployeeId(previousEmployee == null ? null : previousEmployee.getId());
        history.setNextEmployeeId(employee.getId());
        history.setOldStatus(saved.getStatus());
        history.setNewStatus(saved.getStatus());
        history.setChangedBy(admin);
        String reason = request.justification();
        history.setComment(assignmentDescription(previousEmployee, employee)
                + (reason == null || reason.isBlank() ? "" : " — " + reason.trim()));
        history.setCommentVisibleToClient(false);
        historyRepository.saveAndFlush(history);

        return ReclamationResponse.from(saved, true);
    }

    @Transactional(readOnly = true)
    @PreAuthorize(RolePolicy.EMPLOYEE)
    public List<ReclamationResponse> assignedToCurrentEmployee(String username) {
        AppUser employee = authorizationService.requireEmployee(username);
        return reclamationRepository.findByAssignedEmployeeIdOrderByCreatedAtDesc(employee.getId())
                .stream()
                .map(reclamation -> ReclamationResponse.from(reclamation, true))
                .toList();
    }

    public record RecentAssignment(ReclamationResponse claim, java.time.LocalDateTime assignedAt) {}

    @Transactional(readOnly = true)
    @PreAuthorize(RolePolicy.EMPLOYEE)
    public List<RecentAssignment> recentAssignments(String username) {
        var employee = authorizationService.requireEmployee(username);
        return reclamationRepository.recentAssignments(employee.getId(), org.springframework.data.domain.PageRequest.of(0, 5))
                .stream().map(row -> new RecentAssignment(ReclamationResponse.from(row.getClaim(),true),row.getAssignedAt()))
                .toList();
    }

    private String assignmentDescription(AppUser previousEmployee, AppUser employee) {
        String newEmployee = employee.getFullName() + " (id " + employee.getId() + ")";
        if (previousEmployee == null) {
            return "Affectation à " + newEmployee;
        }
        String oldEmployee = previousEmployee.getFullName() + " (id " + previousEmployee.getId() + ")";
        return "Réaffectation de " + oldEmployee + " vers " + newEmployee;
    }
}
