package tn.pfa.smart_reclamation.exception;

// Identifiants incorrects (reponse 401)
public class AuthenticationFailedException extends RuntimeException {

    public AuthenticationFailedException(String message) {
        super(message);
    }
}