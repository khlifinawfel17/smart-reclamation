package tn.pfa.smart_reclamation.repository;

import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.EntityGraph;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import jakarta.persistence.LockModeType;

import tn.pfa.smart_reclamation.entity.Reclamation;
import tn.pfa.smart_reclamation.enums.ReclamationStatus;

public interface ReclamationRepository extends JpaRepository<Reclamation, Long>, JpaSpecificationExecutor<Reclamation> {

    @Override
    @EntityGraph(attributePaths = {"client", "assignedEmployee"})
    Page<Reclamation> findAll(Specification<Reclamation> specification, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Reclamation r where r.id = ?1")
    Optional<Reclamation> findForUpdate(Long id);

    @Query("select r.assignedEmployee.id from Reclamation r where r.id = ?1")
    Optional<Long> currentAssignee(Long id);

    Optional<Reclamation> findByReference(String reference);

    interface AssignmentDate {
        Reclamation getClaim();
        java.time.LocalDateTime getAssignedAt();
    }

    @Query("""
            select r as claim, max(h.changedAt) as assignedAt from Reclamation r
            left join ReclamationHistory h on h.reclamation = r and h.nextEmployeeId = :employeeId
            where r.assignedEmployee.id = :employeeId
            group by r
            order by max(h.changedAt) desc, r.createdAt desc, r.id desc
            """)
    List<AssignmentDate> recentAssignments(Long employeeId, Pageable limit);

    boolean existsByReference(String reference);

    List<Reclamation> findByClientIdOrderByCreatedAtDesc(Long clientId);

    // Verification de propriete : renvoie vide si la reclamation n'appartient pas a ce client
    Optional<Reclamation> findByIdAndClientId(Long id, Long clientId);

    List<Reclamation> findByStatusOrderByCreatedAtDesc(ReclamationStatus status);

    List<Reclamation> findByAssignedEmployeeIdOrderByCreatedAtDesc(Long employeeId);

    List<Reclamation> findAllByOrderByCreatedAtDesc();
}
