package tn.pfa.smart_reclamation.dto.client;

import tn.pfa.smart_reclamation.dto.TunisianPhone;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

// Seuls ces 5 champs sont modifiables. Ni id, ni username, ni password, ni role, ni enabled :
// ils n'existent pas dans ce DTO, donc il est impossible de les modifier par cet endpoint.
public record UpdateClientProfileRequest(

        @NotBlank(message = "Le prénom est obligatoire")
        @Size(max = 45, message = "Le prénom ne peut pas dépasser 45 caractères")
        String firstName,

        @NotBlank(message = "Le nom est obligatoire")
        @Size(max = 45, message = "Le nom ne peut pas dépasser 45 caractères")
        String lastName,

        @NotBlank(message = "L'email est obligatoire")
        @Email(message = "Format d'email invalide")
        @Size(max = 150, message = "L'email ne peut pas dépasser 150 caractères")
        String email,

        @NotBlank(message = TunisianPhone.MESSAGE)
        @Pattern(regexp = TunisianPhone.PATTERN, message = TunisianPhone.MESSAGE)
        String phone,

        @Size(max = 255, message = "L'adresse ne peut pas dépasser 255 caractères")
        String address
) {
}