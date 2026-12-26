package tn.pfa.smart_reclamation.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import tn.pfa.smart_reclamation.entity.ReclamationHistory;

public interface ReclamationHistoryRepository extends JpaRepository<ReclamationHistory, Long> {

    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = "changedBy")
    List<ReclamationHistory> findByReclamationIdOrderByChangedAtAscIdAsc(Long reclamationId);

    List<ReclamationHistory> findByReclamationIdOrderByChangedAtAsc(Long reclamationId);

    List<ReclamationHistory> findByReclamationIdOrderByChangedAtDesc(Long reclamationId);

    // Historique d'un client : verifie en meme temps que la reclamation lui appartient
    List<ReclamationHistory> findByReclamationIdAndReclamationClientIdOrderByChangedAtAsc(
            Long reclamationId, Long clientId);

    // Seulement les lignes dont le commentaire est public
    List<ReclamationHistory> findByReclamationIdAndCommentVisibleToClientTrueOrderByChangedAtAsc(
            Long reclamationId);
}