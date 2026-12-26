package tn.pfa.smart_reclamation.security;

import org.springframework.stereotype.Service;

import tn.pfa.smart_reclamation.entity.AppUser;
import tn.pfa.smart_reclamation.enums.Role;
import tn.pfa.smart_reclamation.exception.AccountDisabledException;
import tn.pfa.smart_reclamation.exception.AuthenticationFailedException;
import tn.pfa.smart_reclamation.exception.AuthorizationFailedException;
import tn.pfa.smart_reclamation.repository.AppUserRepository;

@Service
public class StaffAuthorizationService {

    private final AppUserRepository appUserRepository;

    public StaffAuthorizationService(AppUserRepository appUserRepository) {
        this.appUserRepository = appUserRepository;
    }

    public AppUser requireActiveUser(String username) {
        AppUser user = appUserRepository.findByUsername(username)
                .orElseThrow(() -> new AuthenticationFailedException(
                        "Identité indisponible. Veuillez vous reconnecter."));
        if (!user.isEnabled()) {
            throw new AccountDisabledException("Ce compte est désactivé. Veuillez contacter l'administration.");
        }
        return user;
    }

    public AppUser requireStatusManager(String username) {
        AppUser user = requireActiveUser(username);
        if (user.getRole() != Role.ADMIN && user.getRole() != Role.EMPLOYEE) {
            throw new AuthorizationFailedException("Seuls les employés et administrateurs peuvent modifier le statut.");
        }
        return user;
    }

    public AppUser requireAdmin(String username) {
        AppUser user = requireActiveUser(username);
        if (user.getRole() != Role.ADMIN) {
            throw new AuthorizationFailedException("Seul un administrateur peut effectuer cette action.");
        }
        return user;
    }

    public AppUser requireEmployee(String username) {
        AppUser user = requireActiveUser(username);
        if (user.getRole() != Role.EMPLOYEE) {
            throw new AuthorizationFailedException("Cette action est réservée aux employés.");
        }
        return user;
    }
}
