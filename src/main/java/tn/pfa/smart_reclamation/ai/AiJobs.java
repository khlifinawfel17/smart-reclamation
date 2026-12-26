package tn.pfa.smart_reclamation.ai;

import java.time.LocalDateTime;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import tn.pfa.smart_reclamation.entity.*;
import tn.pfa.smart_reclamation.enums.AnalysisState;
import tn.pfa.smart_reclamation.repository.AiAnalysisRepository;

@Service
public class AiJobs {
    public record Work(long id, String lease, AnalysisInput input) {}
    private final AiAnalysisRepository analyses;
    public AiJobs(AiAnalysisRepository analyses) { this.analyses = analyses; }

    @Transactional(propagation = Propagation.MANDATORY)
    public AiAnalysis enqueue(Reclamation claim) {
        var row = new AiAnalysis();
        row.setReclamation(claim);
        row.setProvider("NONE");
        row.setModel("NONE");
        return analyses.save(row);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Work acquire() {
        var now = LocalDateTime.now();
        var row = analyses.nextJob(now.minusMinutes(5)).orElse(null);
        if (row == null) return null;
        row.setState(AnalysisState.RUNNING);
        row.setStartedAt(now);
        row.setLeaseToken(UUID.randomUUID().toString());
        var claim = row.getReclamation();
        return new Work(row.getId(), row.getLeaseToken(), AnalysisInput.minimize(claim.getSubject(), claim.getDescription()));
    }

    @Transactional
    public void finish(Work job, AiEngine.Result result, String error, long duration) {
        var row = analyses.findForUpdate(job.id()).orElseThrow();
        if (!job.lease().equals(row.getLeaseToken())) return;
        row.setLeaseToken(null);
        row.setDurationMs(duration);
        if (result == null) {
            row.setErrorCode(error);
            row.setState(AnalysisState.FAILED);
            return;
        }
        row.setState(AnalysisState.COMPLETED);
        row.setProvider(result.source());
        row.setModel(result.model());
        row.setCategorySuggestion(result.suggestion().category());
        row.setPrioritySuggestion(result.suggestion().priority());
        row.setReason(result.suggestion().reason());
        row.setSentiment(result.suggestion().sentiment());
        row.setSuggestions(result.suggestion().suggestions());
        row.setGeneratedAt(LocalDateTime.now());
        row.setSummary(result.suggestion().summary());
        row.setKeywords(String.join(",",result.suggestion().keywords()));
        row.setErrorCode(result.errorCode());
    }
}
