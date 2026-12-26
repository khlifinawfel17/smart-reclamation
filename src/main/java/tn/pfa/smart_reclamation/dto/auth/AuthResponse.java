package tn.pfa.smart_reclamation.dto.auth;

import tn.pfa.smart_reclamation.enums.Role;

public record AuthResponse(
        String token,
        Long userId,
        String username,
        String fullName,
        Role role
) {
}