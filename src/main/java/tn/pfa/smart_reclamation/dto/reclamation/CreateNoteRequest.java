package tn.pfa.smart_reclamation.dto.reclamation;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateNoteRequest(
        @NotBlank @Size(max = 2000) String content,
        @NotBlank @Pattern(regexp = "PUBLIC|INTERNAL") String visibility) {
}
