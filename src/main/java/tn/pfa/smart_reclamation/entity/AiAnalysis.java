package tn.pfa.smart_reclamation.entity;

import java.time.LocalDateTime;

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
import tn.pfa.smart_reclamation.enums.Category;
import tn.pfa.smart_reclamation.enums.AnalysisState;
import tn.pfa.smart_reclamation.enums.Priority;
import tn.pfa.smart_reclamation.enums.Sentiment;

@Entity
@Table(name = "ai_analyses")
public class AiAnalysis {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 50)
    private String provider;

    @Column(nullable = false, length = 100)
    private String model;

    @Enumerated(EnumType.STRING)
    @Column(name = "category_suggestion", length = 20)
    private Category categorySuggestion;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private Sentiment sentiment;

    @Enumerated(EnumType.STRING)
    @Column(name = "priority_suggestion", length = 20)
    private Priority prioritySuggestion;

    @Column(columnDefinition = "TEXT")
    private String summary;

    @Column(name = "suggested_response", columnDefinition = "TEXT")
    private String suggestedResponse;

    // Mots-cles separes par des virgules, ex. "internet,coupure,facture"
    @Column(length = 500)
    private String keywords;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reclamation_id", nullable = false)
    private Reclamation reclamation;

    @Enumerated(EnumType.STRING)
    @Column(name = "job_state", nullable = false, columnDefinition = "varchar(16)")
    private AnalysisState state = AnalysisState.PENDING;
    @Column(length = 300)
    private String reason;
    private Long durationMs;
    @Column(length = 32)
    private String errorCode;
    private LocalDateTime startedAt;
    @Column(length = 36)
    private String leaseToken;
    private LocalDateTime acceptedAt;
    private LocalDateTime generatedAt;
    @Column(columnDefinition = "TEXT")
    private String suggestions;

    public LocalDateTime getGeneratedAt() { return generatedAt; }
    public void setGeneratedAt(LocalDateTime time) { generatedAt = time; }
    public java.util.List<String> getSuggestions() {
        return suggestions == null ? java.util.List.of() : suggestions.lines().toList();
    }
    public void setSuggestions(java.util.List<String> values) { suggestions = String.join("\n", values); }

    public AnalysisState getState() { return state; }
    public void setState(AnalysisState state) { this.state = state; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public Long getDurationMs() { return durationMs; }
    public void setDurationMs(Long duration) { durationMs = duration; }
    public String getErrorCode() { return errorCode; }
    public void setErrorCode(String code) { errorCode = code; }
    public LocalDateTime getStartedAt() { return startedAt; }
    public void setStartedAt(LocalDateTime startedAt) { this.startedAt = startedAt; }
    public String getLeaseToken() { return leaseToken; }
    public void setLeaseToken(String token) { leaseToken = token; }
    public LocalDateTime getAcceptedAt() { return acceptedAt; }
    public void setAcceptedAt(LocalDateTime time) { acceptedAt = time; }

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getProvider() { return provider; }
    public void setProvider(String provider) { this.provider = provider; }

    public String getModel() { return model; }
    public void setModel(String model) { this.model = model; }

    public Category getCategorySuggestion() { return categorySuggestion; }
    public void setCategorySuggestion(Category categorySuggestion) { this.categorySuggestion = categorySuggestion; }

    public Sentiment getSentiment() { return sentiment; }
    public void setSentiment(Sentiment sentiment) { this.sentiment = sentiment; }

    public Priority getPrioritySuggestion() { return prioritySuggestion; }
    public void setPrioritySuggestion(Priority prioritySuggestion) { this.prioritySuggestion = prioritySuggestion; }

    public String getSummary() { return summary; }
    public void setSummary(String summary) { this.summary = summary; }

    public String getSuggestedResponse() { return suggestedResponse; }
    public void setSuggestedResponse(String suggestedResponse) { this.suggestedResponse = suggestedResponse; }

    public String getKeywords() { return keywords; }
    public void setKeywords(String keywords) { this.keywords = keywords; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public Reclamation getReclamation() { return reclamation; }
    public void setReclamation(Reclamation reclamation) { this.reclamation = reclamation; }
}