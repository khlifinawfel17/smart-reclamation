package tn.pfa.smart_reclamation.dto.reclamation;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tn.pfa.smart_reclamation.enums.Category;

// Pas de priorite, de statut ni de client : le serveur les determine lui-meme
public record ReclamationRequest(

        @NotBlank(message = "Le sujet est obligatoire")
        @Size(max = 150, message = "Le sujet ne peut pas dépasser 150 caractères")
        String subject,

        @NotBlank(message = "La description est obligatoire")
        @Size(min = 10, max = 2000, message = "La description doit contenir entre 10 et 2000 caractères")
        String description,

        @NotNull(message = "La catégorie est obligatoire")
        Category category
) {
}