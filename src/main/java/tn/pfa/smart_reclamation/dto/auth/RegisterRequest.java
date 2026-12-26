package tn.pfa.smart_reclamation.dto.auth;

import tn.pfa.smart_reclamation.dto.TunisianPhone;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

// Le role n'est volontairement PAS ici : une inscription cree toujours un CLIENT
public record RegisterRequest(

        @NotBlank(message = "Le nom d'utilisateur est obligatoire")
        @Size(min = 3, max = 50, message = "Le nom d'utilisateur doit contenir entre 3 et 50 caractères")
        @Pattern(regexp = "^[A-Za-z0-9._-]+$",
                message = "Le nom d'utilisateur ne peut contenir que des lettres, chiffres, point, tiret et underscore")
        String username,

        @NotBlank(message = "Le mot de passe est obligatoire")
        @Size(min = 8, max = 72, message = "Le mot de passe doit contenir entre 8 et 72 caractères")
        String password,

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

    // Evite d'afficher le mot de passe si l'objet est ecrit dans un log
    @Override
    public String toString() {
        return "RegisterRequest[username=" + username + ", email=" + email + ", password=***]";
    }
}