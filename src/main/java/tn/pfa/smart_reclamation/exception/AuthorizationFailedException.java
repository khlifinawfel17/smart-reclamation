package tn.pfa.smart_reclamation.exception;

// L'utilisateur est authentifié mais son rôle ne permet pas cette action (403).
public class AuthorizationFailedException extends RuntimeException {

    public AuthorizationFailedException(String message) {
        super(message);
    }
}
