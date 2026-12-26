package tn.pfa.smart_reclamation.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import tn.pfa.smart_reclamation.entity.ReclamationNote;

public interface ReclamationNoteRepository extends JpaRepository<ReclamationNote, Long> {

    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = "author")
    List<ReclamationNote> findByReclamationIdOrderByCreatedAtAscIdAsc(Long reclamationId);

    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = "author")
    List<ReclamationNote> findByReclamationIdAndVisibilityOrderByCreatedAtAscIdAsc(
            Long reclamationId, tn.pfa.smart_reclamation.enums.Visibility visibility);

    List<ReclamationNote> findByReclamationIdOrderByCreatedAtAsc(Long reclamationId);

    List<ReclamationNote> findByReclamationIdOrderByCreatedAtDesc(Long reclamationId);
}
