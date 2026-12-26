package tn.pfa.smart_reclamation.dto.ai;

import jakarta.validation.constraints.*;

public record FeedbackRequest(@NotNull @Positive Long analysisId, @NotNull @Min(0) @Max(2) Integer suggestionIndex,
        Boolean useful, Action action, @Size(max=500) String comment, @Size(max=500) String adaptedText) {
    public enum Action { USE, ADAPT, IGNORE }
    @AssertTrue(message="Indiquer une action ou un avis et réserver le texte adapté à l’action ADAPT.")
    public boolean isConsistent() {
        return (action != null || useful != null) && (action == Action.ADAPT
                ? adaptedText != null && !adaptedText.isBlank() : adaptedText == null);
    }
}
