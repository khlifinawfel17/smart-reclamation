package tn.pfa.smart_reclamation.dto.reclamation;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record AssignReclamationRequest(
        @NotNull(message = "L'identifiant de l'employé est obligatoire")
        @Positive(message = "L'identifiant de l'employé doit être positif")
        Long employeeId,
        @jakarta.validation.constraints.PositiveOrZero Long expectedEmployeeId,
        @jakarta.validation.constraints.Size(max=500) String justification
) {
    public AssignReclamationRequest(Long employeeId) {
        this(employeeId,null,null);
    }
}
