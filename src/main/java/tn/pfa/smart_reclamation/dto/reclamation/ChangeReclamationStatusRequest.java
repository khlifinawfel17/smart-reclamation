package tn.pfa.smart_reclamation.dto.reclamation;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tn.pfa.smart_reclamation.enums.ReclamationStatus;

public record ChangeReclamationStatusRequest(
        @NotNull(message = "Le nouveau statut est obligatoire")
        ReclamationStatus status,

        @Size(max = 1000, message = "Le commentaire ne peut pas dépasser 1000 caractères")
        String comment,
        ReclamationStatus expectedStatus
) {
    public ChangeReclamationStatusRequest(ReclamationStatus status, String comment) {
        this(status, comment, null);
    }
}
