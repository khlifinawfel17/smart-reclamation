package tn.pfa.smart_reclamation.dto.client;

import tn.pfa.smart_reclamation.enums.Role;

// Aucun champ password. id = identifiant du Client.
public record ClientProfileResponse(
        Long id,
        String username,
        String firstName,
        String lastName,
        String fullName,
        String email,
        String phone,
        String address,
        Role role
) {
}