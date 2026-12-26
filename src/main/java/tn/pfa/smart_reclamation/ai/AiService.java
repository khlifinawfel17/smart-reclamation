package tn.pfa.smart_reclamation.ai;

import java.time.LocalDateTime;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import tn.pfa.smart_reclamation.dto.ai.*;
import tn.pfa.smart_reclamation.entity.*;
import tn.pfa.smart_reclamation.enums.*;
import tn.pfa.smart_reclamation.exception.*;
import tn.pfa.smart_reclamation.repository.*;
import tn.pfa.smart_reclamation.security.*;

@Service
public class AiService {
    private final AiFeedbackRepository feedback;
    private final AiConfig config;
    private final AiJobs jobs;
    private final AiAnalysisRepository analyses;
    private final ReclamationRepository claims;
    private final ReclamationHistoryRepository history;
    private final StaffAuthorizationService accounts;
    private final ReclamationAccess access;
    public AiService(AiFeedbackRepository feedback, AiConfig config, AiJobs jobs, AiAnalysisRepository analyses, ReclamationRepository claims,
                     ReclamationHistoryRepository history, StaffAuthorizationService accounts, ReclamationAccess access) {
        this.feedback=feedback;
        this.config=config; this.jobs=jobs; this.analyses=analyses; this.claims=claims;
        this.history=history; this.accounts=accounts; this.access=access;
    }

    @Transactional(propagation=Propagation.REQUIRES_NEW, isolation=Isolation.READ_COMMITTED)
    public void scheduleNewClaim(long id) {
        if (!config.available()) return;
        var claim = claims.findForUpdate(id).orElseThrow();
        // Le verrou du dossier sérialise ses producteurs, même avant la première analyse.
        if (analyses.findFirstByReclamationIdOrderByIdDesc(id).isEmpty()) jobs.enqueue(claim);
    }

    @PreAuthorize(RolePolicy.STAFF)
    @Transactional(readOnly=true)
    public AiAnalysisResponse get(long id, String username, Long analysisId) {
        var actor = accounts.requireStatusManager(username);
        var claim = claims.findById(id).orElseThrow(() -> new ResourceNotFoundException("Réclamation",id));
        access.check(actor,claim);
        var row = analysisId == null ? latest(id) : analyses.findByIdAndReclamationId(analysisId,id)
                .orElseThrow(() -> new ResourceNotFoundException("Analyse",analysisId));
        return AiAnalysisResponse.from(row,feedback.list(row.getId()));
    }

    @PreAuthorize(RolePolicy.STAFF)
    @Transactional
    public AiAnalysisResponse retry(long id, String username) {
        var claim = lockedClaim(id,accounts.requireStatusManager(username));
        if (!config.available()) throw new BusinessException("Analyse IA désactivée.");
        var previous = analyses.findTopByReclamationIdOrderByIdDesc(id);
        if (previous.isPresent()) {
            var row = previous.get();
            if (row.getState() == AnalysisState.PENDING || row.getState() == AnalysisState.RUNNING)
                return AiAnalysisResponse.from(row,feedback.list(row.getId()));
            if (row.getCreatedAt().isAfter(LocalDateTime.now().minusMinutes(1)))
                throw new BusinessException("Une relance est possible une minute après la dernière demande.");
        }
        return AiAnalysisResponse.from(jobs.enqueue(claim));
    }

    @PreAuthorize(RolePolicy.STAFF)
    @Transactional
    public AiAnalysisResponse accept(long id, String username, ReviewRequest request) {
        var actor = accounts.requireStatusManager(username);
        var claim = lockedClaim(id,actor);
        var row = analyses.findTopByReclamationIdOrderByIdDesc(id)
                .orElseThrow(() -> new ResourceNotFoundException("Analyse de la réclamation",id));
        if (!row.getId().equals(request.analysisId()) || row.getState()!=AnalysisState.COMPLETED || row.getAcceptedAt()!=null)
            throw new BusinessException("Seule la dernière analyse terminée et non validée peut être acceptée.");
        Category category = request.category()==null ? row.getCategorySuggestion() : request.category();
        Priority priority = request.priority()==null ? row.getPrioritySuggestion() : request.priority();
        var event = new ReclamationHistory();
        event.setEventType(EventType.AI_REVIEWED);
        event.setReclamation(claim);
        event.setChangedBy(actor);
        event.setOldStatus(claim.getStatus());
        event.setNewStatus(claim.getStatus());
        event.setOldValue(claim.getCategory() + "/" + claim.getPriority());
        event.setNewValue(category + "/" + priority);
        event.setComment("Validation de l’analyse " + row.getId());
        event.setCommentVisibleToClient(false);
        claim.setCategory(category);
        claim.setPriority(priority);
        row.setAcceptedAt(LocalDateTime.now());
        history.save(event);
        return AiAnalysisResponse.from(row,feedback.list(row.getId()));
    }

    @PreAuthorize(RolePolicy.STAFF)
    @Transactional
    public AiAnalysisResponse recordFeedback(long id, String username, FeedbackRequest request) {
        var actor = accounts.requireStatusManager(username);
        lockedClaim(id,actor);
        var row = analyses.findTopByReclamationIdOrderByIdDesc(id)
                .orElseThrow(() -> new ResourceNotFoundException("Analyse de la réclamation",id));
        if (!row.getId().equals(request.analysisId()) || row.getState() != AnalysisState.COMPLETED)
            throw new BusinessException("Le feedback exige la dernière analyse terminée.");
        if (request.suggestionIndex() >= row.getSuggestions().size())
            throw new BusinessException("Cette piste est absente de l’analyse.");
        feedback.save(actor.getId(),request);
        return AiAnalysisResponse.from(row,feedback.list(row.getId()));
    }

    private AiAnalysis latest(long id) {
        return analyses.findFirstByReclamationIdOrderByIdDesc(id)
                .orElseThrow(() -> new ResourceNotFoundException("Analyse de la réclamation",id));
    }
    private Reclamation lockedClaim(long id, AppUser actor) {
        var claim = claims.findForUpdate(id).orElseThrow(() -> new ResourceNotFoundException("Réclamation",id));
        access.check(actor,claim);
        return claim;
    }
}
