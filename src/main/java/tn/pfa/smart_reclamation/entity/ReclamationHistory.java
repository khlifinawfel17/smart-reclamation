package tn.pfa.smart_reclamation.entity;

import java.time.LocalDateTime;

import tn.pfa.smart_reclamation.enums.EventType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import tn.pfa.smart_reclamation.enums.ReclamationStatus;

@Entity
@Table(name = "reclamation_history")
public class ReclamationHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Peut etre null : a la creation, il n'y a pas d'ancien statut
    @Enumerated(EnumType.STRING)
    @Column(name = "old_status", length = 20)
    private ReclamationStatus oldStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "new_status", nullable = false, length = 20)
    private ReclamationStatus newStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", columnDefinition = "varchar(32)")
    private EventType eventType;
    @Column(name = "previous_employee_id")
    private Long previousEmployeeId;
    @Column(name = "next_employee_id")
    private Long nextEmployeeId;

    @Column(name = "note_id", updatable = false)
    private Long noteId;
    public Long getNoteId() { return noteId; }
    public void setNoteId(Long id) { noteId = id; }

    public EventType getEventType() { return eventType; }
    public void setEventType(EventType type) { eventType = type; }
    public Long getPreviousEmployeeId() { return previousEmployeeId; }
    public void setPreviousEmployeeId(Long id) { previousEmployeeId = id; }
    public Long getNextEmployeeId() { return nextEmployeeId; }
    public void setNextEmployeeId(Long id) { nextEmployeeId = id; }

    @Column(name = "old_value", length = 64)
    private String oldValue;
    @Column(name = "new_value", length = 64)
    private String newValue;
    public String getOldValue() { return oldValue; }
    public void setOldValue(String value) { oldValue = value; }
    public String getNewValue() { return newValue; }
    public void setNewValue(String value) { newValue = value; }

    @Column(length = 1000)
    private String comment;

    // Par defaut le commentaire est interne. Un employe peut le rendre visible
    // pour le client (par exemple le motif d'un rejet).
    @Column(name = "comment_visible_to_client", nullable = false)
    private boolean commentVisibleToClient = false;

    @Column(name = "changed_at", nullable = false, updatable = false)
    private LocalDateTime changedAt;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reclamation_id", nullable = false)
    private Reclamation reclamation;

    // Un client qui depose sa reclamation apparait ici avec son propre compte
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "changed_by_id", nullable = false)
    private AppUser changedBy;

    @PrePersist
    protected void onCreate() {
        if (this.changedAt == null) {
            this.changedAt = LocalDateTime.now();
        }
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public ReclamationStatus getOldStatus() { return oldStatus; }
    public void setOldStatus(ReclamationStatus oldStatus) { this.oldStatus = oldStatus; }

    public ReclamationStatus getNewStatus() { return newStatus; }
    public void setNewStatus(ReclamationStatus newStatus) { this.newStatus = newStatus; }

    public String getComment() { return comment; }
    public void setComment(String comment) { this.comment = comment; }

    public boolean isCommentVisibleToClient() { return commentVisibleToClient; }
    public void setCommentVisibleToClient(boolean commentVisibleToClient) {
        this.commentVisibleToClient = commentVisibleToClient;
    }

    public LocalDateTime getChangedAt() { return changedAt; }
    public void setChangedAt(LocalDateTime changedAt) { this.changedAt = changedAt; }

    public Reclamation getReclamation() { return reclamation; }
    public void setReclamation(Reclamation reclamation) { this.reclamation = reclamation; }

    public AppUser getChangedBy() { return changedBy; }
    public void setChangedBy(AppUser changedBy) { this.changedBy = changedBy; }
}