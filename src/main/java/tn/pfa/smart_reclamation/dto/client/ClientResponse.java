package tn.pfa.smart_reclamation.dto.client;

public record ClientResponse(
        Long id,
        String firstName,
        String lastName,
        String email,
        String phone,
        String address
) {
}