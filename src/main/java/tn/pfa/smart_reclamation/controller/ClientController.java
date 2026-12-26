package tn.pfa.smart_reclamation.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import tn.pfa.smart_reclamation.dto.client.ClientProfileResponse;
import tn.pfa.smart_reclamation.dto.client.UpdateClientProfileRequest;
import org.springframework.security.core.Authentication;
import tn.pfa.smart_reclamation.service.ClientService;

@RestController
@RequestMapping("/api/clients")
public class ClientController {

    private final ClientService clientService;

    public ClientController(ClientService clientService) {
        this.clientService = clientService;
    }

    @GetMapping("/me")
    public ResponseEntity<ClientProfileResponse> getMyProfile(
            Authentication authentication) {
        String username = authentication.getName();
        return ResponseEntity.ok(clientService.getMyProfile(username));
    }

    @PutMapping("/me")
    public ResponseEntity<ClientProfileResponse> updateMyProfile(
            Authentication authentication,
            @Valid @RequestBody UpdateClientProfileRequest request) {
        String username = authentication.getName();
        return ResponseEntity.ok(clientService.updateMyProfile(username, request));
    }
}