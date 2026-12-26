package tn.pfa.smart_reclamation.dto.user;

import tn.pfa.smart_reclamation.enums.Role;

// No password field: a password never leaves the API
public record UserResponse(
        Long id,
        String username,
        String fullName,
        String email,
        Role role,
        boolean enabled
) {
}