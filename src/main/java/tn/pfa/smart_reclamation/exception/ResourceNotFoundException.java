package tn.pfa.smart_reclamation.exception;

// Levee quand une ressource demandee n'existe pas (client, reclamation, utilisateur...)
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }

    public ResourceNotFoundException(String resourceName, Long id) {
        super(resourceName + " introuvable avec l'identifiant " + id);
    }
}