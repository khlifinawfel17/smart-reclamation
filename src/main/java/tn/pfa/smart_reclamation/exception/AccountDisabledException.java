package tn.pfa.smart_reclamation.exception;

// Compte desactive (reponse 403)
public class AccountDisabledException extends RuntimeException {

    public AccountDisabledException(String message) {
        super(message);
    }
}