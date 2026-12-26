package tn.pfa.smart_reclamation.exception;

// Token JWT invalide, falsifie ou expire (reponse 401)
public class InvalidTokenException extends RuntimeException {

    public InvalidTokenException(String message) {
        super(message);
    }
}