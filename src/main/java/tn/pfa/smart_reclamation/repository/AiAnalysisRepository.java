package tn.pfa.smart_reclamation.repository;

import java.util.List;
import java.util.Optional;
import java.time.LocalDateTime;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import org.springframework.data.jpa.repository.JpaRepository;

import tn.pfa.smart_reclamation.entity.AiAnalysis;

public interface AiAnalysisRepository extends JpaRepository<AiAnalysis, Long> {

    Optional<AiAnalysis> findByIdAndReclamationId(Long analysisId, Long reclamationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<AiAnalysis> findTopByReclamationIdOrderByIdDesc(Long reclamationId);

    Optional<AiAnalysis> findFirstByReclamationIdOrderByIdDesc(Long reclamationId);

    @Query(value = """
            SELECT * FROM ai_analyses WHERE job_state = 'PENDING'
            OR (job_state = 'RUNNING' AND started_at < :cutoff)
            ORDER BY id LIMIT 1 FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)
    Optional<AiAnalysis> nextJob(LocalDateTime cutoff);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from AiAnalysis a where a.id = ?1")
    Optional<AiAnalysis> findForUpdate(long id);

    List<AiAnalysis> findByReclamationIdOrderByCreatedAtDesc(Long reclamationId);
}
