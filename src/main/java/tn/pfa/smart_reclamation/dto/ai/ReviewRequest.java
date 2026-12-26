package tn.pfa.smart_reclamation.dto.ai;

import jakarta.validation.constraints.*;
import tn.pfa.smart_reclamation.enums.*;

public record ReviewRequest(@NotNull @Positive Long analysisId, Category category, Priority priority) {}
