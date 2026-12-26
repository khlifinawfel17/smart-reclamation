package tn.pfa.smart_reclamation.entity;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import com.fasterxml.jackson.annotation.JsonIgnore;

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
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import tn.pfa.smart_reclamation.enums.Category;
import tn.pfa.smart_reclamation.enums.Priority;
import tn.pfa.smart_reclamation.enums.ReclamationStatus;

@Entity
@Table(name = "reclamations")
public class Reclamation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Générée par le service et immuable après insertion, ex. REC-2026-K7M2XQ9P4V6C8D3A.
    @Column(nullable = false, unique = true, updatable = false, length = 30)
    private String reference;

    @Column(nullable = false, length = 150)
    private String subject;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Category category;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Priority priority;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ReclamationStatus status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    // C'est ce champ que le backend comparera au client connecte
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "client_id", nullable = false)
    private Client client;

    // Facultatif : pas d'employe a la creation
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_employee_id")
    private AppUser assignedEmployee;

    @JsonIgnore
    @OneToMany(mappedBy = "reclamation")
    @OrderBy("changedAt ASC")
    private List<ReclamationHistory> history = new ArrayList<>();

    @JsonIgnore
    @OneToMany(mappedBy = "reclamation")
    @OrderBy("createdAt ASC")
    private List<ReclamationNote> internalNotes = new ArrayList<>();

    @JsonIgnore
    @OneToMany(mappedBy = "reclamation")
    @OrderBy("createdAt DESC")
    private List<AiAnalysis> aiAnalyses = new ArrayList<>();

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
        if (this.status == null) {
            this.status = ReclamationStatus.NEW;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getReference() { return reference; }
    public void setReference(String reference) {
        if (id != null && !Objects.equals(this.reference, reference)) {
            throw new IllegalStateException("La référence d'une réclamation est immuable après sa création");
        }
        this.reference = reference;
    }

    public String getSubject() { return subject; }
    public void setSubject(String subject) { this.subject = subject; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public Category getCategory() { return category; }
    public void setCategory(Category category) { this.category = category; }

    public Priority getPriority() { return priority; }
    public void setPriority(Priority priority) { this.priority = priority; }

    public ReclamationStatus getStatus() { return status; }
    public void setStatus(ReclamationStatus status) { this.status = status; }

    public LocalDateTime getCreatedAt() { return createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }

    public Client getClient() { return client; }
    public void setClient(Client client) { this.client = client; }

    public AppUser getAssignedEmployee() { return assignedEmployee; }
    public void setAssignedEmployee(AppUser assignedEmployee) { this.assignedEmployee = assignedEmployee; }

    public List<ReclamationHistory> getHistory() { return history; }
    public void setHistory(List<ReclamationHistory> history) { this.history = history; }

    public List<ReclamationNote> getInternalNotes() { return internalNotes; }
    public void setInternalNotes(List<ReclamationNote> internalNotes) { this.internalNotes = internalNotes; }

    public List<AiAnalysis> getAiAnalyses() { return aiAnalyses; }
    public void setAiAnalyses(List<AiAnalysis> aiAnalyses) { this.aiAnalyses = aiAnalyses; }
}
