package tn.pfa.smart_reclamation.exception;

// Levee quand une regle metier est violee
// (ex. nom d'utilisateur deja pris, transition de statut interdite)
public class BusinessException extends RuntimeException {

    public BusinessException(String message) {
        super(message);
    }
}