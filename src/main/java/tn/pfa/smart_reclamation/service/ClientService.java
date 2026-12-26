package tn.pfa.smart_reclamation.service;

import tn.pfa.smart_reclamation.dto.TunisianPhone;

import org.springframework.stereotype.Service;
import org.springframework.security.access.prepost.PreAuthorize;
import tn.pfa.smart_reclamation.security.RolePolicy;
import org.springframework.transaction.annotation.Transactional;

import tn.pfa.smart_reclamation.dto.client.ClientProfileResponse;
import tn.pfa.smart_reclamation.dto.client.UpdateClientProfileRequest;
import tn.pfa.smart_reclamation.entity.AppUser;
import tn.pfa.smart_reclamation.entity.Client;
import tn.pfa.smart_reclamation.exception.AccountDisabledException;
import tn.pfa.smart_reclamation.exception.AuthenticationFailedException;
import tn.pfa.smart_reclamation.exception.BusinessException;
import tn.pfa.smart_reclamation.exception.ResourceNotFoundException;
import tn.pfa.smart_reclamation.repository.AppUserRepository;

@Service
public class ClientService {


    private final AppUserRepository appUserRepository;

    public ClientService(AppUserRepository appUserRepository) {
        this.appUserRepository = appUserRepository;
    }

    // Le username vient d'un token verifie, jamais d'un parametre du frontend
    @Transactional(readOnly = true)
    @PreAuthorize(RolePolicy.CLIENT)
    public ClientProfileResponse getMyProfile(String username) {
        AppUser user = loadClientAccount(username);
        return toResponse(user, user.getClient());
    }

    @Transactional
    @PreAuthorize(RolePolicy.CLIENT)
    public ClientProfileResponse updateMyProfile(String username, UpdateClientProfileRequest request) {
        AppUser user = loadClientAccount(username);
        Client client = user.getClient();

        String email = request.email().trim().toLowerCase();
        String firstName = request.firstName().trim();
        String lastName = request.lastName().trim();

        // On ne verifie le doublon que si l'email change (sinon on se trouverait soi-meme)
        if (!email.equals(user.getEmail()) && appUserRepository.existsByEmail(email)) {
            throw new BusinessException("Cette adresse email est déjà utilisée.");
        }

        // Seuls les champs autorises sont modifies : jamais username, password, role ni enabled
        client.setFirstName(firstName);
        client.setLastName(lastName);
        client.setPhone(TunisianPhone.normalize(request.phone()));
        client.setEmail(email);
        client.setAddress(normalizeAddress(request.address()));

        user.setFullName(firstName + " " + lastName);
        user.setEmail(email);

        // saveAndFlush envoie l'UPDATE tout de suite (le Client modifie est dans la meme transaction) :
        // une violation d'unicite devient une reponse 409 propre
        appUserRepository.saveAndFlush(user);

        return toResponse(user, client);
    }

    public AppUser loadClientAccount(String username) {
        AppUser user = appUserRepository.findByUsername(username)
                .orElseThrow(() -> new AuthenticationFailedException(
                        "Identité indisponible. Veuillez vous reconnecter."));
        if (!user.isEnabled()) {
            throw new AccountDisabledException("Ce compte est désactivé. Veuillez contacter l'administration.");
        }
        // Un compte ADMIN ou EMPLOYEE n'a pas de Client
        if (user.getClient() == null) {
            throw new ResourceNotFoundException("Profil client introuvable pour ce compte.");
        }
        return user;
    }

    private ClientProfileResponse toResponse(AppUser user, Client client) {
        return new ClientProfileResponse(
                client.getId(),
                user.getUsername(),
                client.getFirstName(),
                client.getLastName(),
                user.getFullName(),
                user.getEmail(),
                client.getPhone(),
                client.getAddress(),
                user.getRole());
    }

    private String normalizeAddress(String address) {
        if (address == null || address.isBlank()) {
            return null;
        }
        return address.trim();
    }
}