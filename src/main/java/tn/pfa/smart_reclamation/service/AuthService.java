package tn.pfa.smart_reclamation.service;

import tn.pfa.smart_reclamation.dto.TunisianPhone;

import java.nio.charset.StandardCharsets;
import java.util.Optional;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import tn.pfa.smart_reclamation.dto.auth.AuthResponse;
import tn.pfa.smart_reclamation.dto.auth.LoginRequest;
import tn.pfa.smart_reclamation.dto.auth.RegisterRequest;
import tn.pfa.smart_reclamation.dto.user.UserResponse;
import tn.pfa.smart_reclamation.entity.AppUser;
import tn.pfa.smart_reclamation.entity.Client;
import tn.pfa.smart_reclamation.enums.Role;
import tn.pfa.smart_reclamation.exception.AccountDisabledException;
import tn.pfa.smart_reclamation.exception.AuthenticationFailedException;
import tn.pfa.smart_reclamation.exception.BusinessException;
import tn.pfa.smart_reclamation.repository.AppUserRepository;
import tn.pfa.smart_reclamation.repository.ClientRepository;
import tn.pfa.smart_reclamation.security.JwtService;

@Service
public class AuthService {

    private static final int BCRYPT_MAX_BYTES = 72;
    private static final String GENERIC_LOGIN_ERROR = "Nom d'utilisateur ou mot de passe incorrect.";

    private final AppUserRepository appUserRepository;
    private final ClientRepository clientRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    // Hash factice, utilise quand le username n'existe pas : le temps de reponse reste le meme
    private final String dummyHash;

    public AuthService(AppUserRepository appUserRepository,
                       ClientRepository clientRepository,
                       PasswordEncoder passwordEncoder,
                       JwtService jwtService) {
        this.appUserRepository = appUserRepository;
        this.clientRepository = clientRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.dummyHash = passwordEncoder.encode("mot-de-passe-factice");
    }

    // Une seule transaction : si une etape echoue, Client et AppUser sont tous les deux annules
    @Transactional
    public UserResponse register(RegisterRequest request) {
        String username = request.username().trim();
        String email = request.email().trim().toLowerCase();
        String firstName = request.firstName().trim();
        String lastName = request.lastName().trim();

        if (appUserRepository.existsByUsername(username)) {
            throw new BusinessException("Ce nom d'utilisateur est déjà utilisé.");
        }
        if (appUserRepository.existsByEmail(email)) {
            throw new BusinessException("Cette adresse email est déjà utilisée.");
        }
        if (exceedsBcryptLimit(request.password())) {
            throw new BusinessException("Le mot de passe est trop long.");
        }

        // 1) Le client d'abord : AppUser a besoin d'un Client deja enregistre
        Client client = new Client();
        client.setFirstName(firstName);
        client.setLastName(lastName);
        client.setPhone(TunisianPhone.normalize(request.phone()));
        client.setEmail(email);
        client.setAddress(normalizeAddress(request.address()));
        Client savedClient = clientRepository.save(client);

        // 2) Le compte : le role est impose ici, jamais lu depuis la requete
        AppUser user = new AppUser();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setFullName(firstName + " " + lastName);
        user.setEmail(email);
        user.setRole(Role.CLIENT);
        user.setEnabled(true);
        user.setClient(savedClient);
        AppUser savedUser = appUserRepository.save(user);

        return toUserResponse(savedUser);
    }

    @Transactional(readOnly = true)
    public UserResponse current(String username) {
        return toUserResponse(appUserRepository.findByUsername(username)
                .orElseThrow(() -> new AuthenticationFailedException(GENERIC_LOGIN_ERROR)));
    }

    public AuthResponse login(LoginRequest request) {
        // Un mot de passe de plus de 72 octets ne peut pas exister (refuse a l'inscription)
        if (exceedsBcryptLimit(request.password())) {
            throw new AuthenticationFailedException(GENERIC_LOGIN_ERROR);
        }

        Optional<AppUser> found = appUserRepository.findByUsername(request.username().trim());

        // Username inconnu : on fait quand meme une comparaison BCrypt, puis meme message que "mauvais mot de passe"
        if (found.isEmpty()) {
            passwordEncoder.matches(request.password(), dummyHash);
            throw new AuthenticationFailedException(GENERIC_LOGIN_ERROR);
        }

        AppUser user = found.get();

        // matches() compare le mot de passe saisi au hash BCrypt ; jamais de comparaison en clair
        if (!passwordEncoder.matches(request.password(), user.getPassword())) {
            throw new AuthenticationFailedException(GENERIC_LOGIN_ERROR);
        }

        // Le compte desactive n'est revele qu'a quelqu'un qui connait le bon mot de passe
        if (!user.isEnabled()) {
            throw new AccountDisabledException("Ce compte est désactivé. Veuillez contacter l'administration.");
        }

        String token = jwtService.generateToken(user);
        return new AuthResponse(token, user.getId(), user.getUsername(), user.getFullName(), user.getRole());
    }

    // BCrypt ne lit que les 72 premiers octets (les accents prennent 2 octets)
    private boolean exceedsBcryptLimit(String password) {
        return password.getBytes(StandardCharsets.UTF_8).length > BCRYPT_MAX_BYTES;
    }

    private String normalizeAddress(String address) {
        if (address == null || address.isBlank()) {
            return null;
        }
        return address.trim();
    }

    private UserResponse toUserResponse(AppUser user) {
        return new UserResponse(
                user.getId(),
                user.getUsername(),
                user.getFullName(),
                user.getEmail(),
                user.getRole(),
                user.isEnabled());
    }
}