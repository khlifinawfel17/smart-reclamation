package tn.pfa.smart_reclamation.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.ModelAttribute;
import tn.pfa.smart_reclamation.dto.reclamation.ReclamationPage;
import tn.pfa.smart_reclamation.dto.reclamation.ReclamationSearch;
import tn.pfa.smart_reclamation.service.ReclamationSearchService;
import tn.pfa.smart_reclamation.dto.reclamation.ReclamationRequest;
import tn.pfa.smart_reclamation.dto.reclamation.ReclamationResponse;
import tn.pfa.smart_reclamation.dto.reclamation.AssignReclamationRequest;
import tn.pfa.smart_reclamation.dto.reclamation.ChangeReclamationStatusRequest;
import org.springframework.security.core.Authentication;
import tn.pfa.smart_reclamation.service.ReclamationAssignmentService;
import tn.pfa.smart_reclamation.service.ReclamationService;
import tn.pfa.smart_reclamation.service.ReclamationStatusService;

@RestController
@RequestMapping("/api/reclamations")
public class ReclamationController {

    private final ReclamationSearchService search;
    private final ReclamationService reclamationService;
    private final ReclamationStatusService reclamationStatusService;
    private final ReclamationAssignmentService reclamationAssignmentService;

    public ReclamationController(ReclamationSearchService search, ReclamationService reclamationService,
                                 ReclamationStatusService reclamationStatusService,
                                 ReclamationAssignmentService reclamationAssignmentService) {
        this.search = search;
        this.reclamationService = reclamationService;
        this.reclamationStatusService = reclamationStatusService;
        this.reclamationAssignmentService = reclamationAssignmentService;
    }

    @GetMapping
    public ReclamationPage search(Authentication authentication,
                                  @Valid @ModelAttribute ReclamationSearch filters) {
        return search.search(authentication.getName(), filters);
    }

    @GetMapping("/{id}")
    public ReclamationResponse detail(Authentication authentication, @PathVariable long id) {
        return search.detail(authentication.getName(),id);
    }

    @PostMapping
    public ResponseEntity<ReclamationResponse> createReclamation(
            Authentication authentication,
            @Valid @RequestBody ReclamationRequest request) {
        String username = authentication.getName();
        ReclamationResponse response = reclamationService.createReclamation(username, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PatchMapping("/{reclamationId}/status")
    public ResponseEntity<ReclamationResponse> changeStatus(
            @PathVariable Long reclamationId,
            Authentication authentication,
            @Valid @RequestBody ChangeReclamationStatusRequest request) {
        String username = authentication.getName();
        return ResponseEntity.ok(reclamationStatusService.changeStatus(reclamationId, username, request));
    }

    @PatchMapping("/{reclamationId}/assignment")
    public ResponseEntity<ReclamationResponse> assignEmployee(
            @PathVariable Long reclamationId,
            Authentication authentication,
            @Valid @RequestBody AssignReclamationRequest request) {
        String username = authentication.getName();
        return ResponseEntity.ok(reclamationAssignmentService.assign(reclamationId, username, request));
    }

    @GetMapping("/assigned-to-me/recent")
    public java.util.List<ReclamationAssignmentService.RecentAssignment> recentAssignments(Authentication authentication) {
        return reclamationAssignmentService.recentAssignments(authentication.getName());
    }

    @GetMapping("/assigned-to-me")
    public ResponseEntity<java.util.List<ReclamationResponse>> assignedToMe(
            Authentication authentication) {
        String username = authentication.getName();
        return ResponseEntity.ok(reclamationAssignmentService.assignedToCurrentEmployee(username));
    }
}
