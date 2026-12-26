package tn.pfa.smart_reclamation.security;

import org.springframework.stereotype.Component;
import tn.pfa.smart_reclamation.entity.AppUser;
import tn.pfa.smart_reclamation.entity.Reclamation;
import tn.pfa.smart_reclamation.exception.AuthorizationFailedException;

@Component
public class ReclamationAccess {
    public void check(AppUser actor, Reclamation claim) {
        boolean permitted = switch (actor.getRole()) {
            case ADMIN -> true;
            case CLIENT -> actor.getClient() != null && actor.getClient().getId().equals(claim.getClient().getId());
            case EMPLOYEE -> claim.getAssignedEmployee() != null && actor.getId().equals(claim.getAssignedEmployee().getId());
        };
        if (!permitted) {
            throw new AuthorizationFailedException("Accès à cette réclamation refusé.");
        }
    }
}
