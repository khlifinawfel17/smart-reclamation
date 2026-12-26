package tn.pfa.smart_reclamation.exception;

import java.time.LocalDateTime;
import java.util.Map;

import com.fasterxml.jackson.annotation.JsonInclude;

// Format unique de toutes les reponses d'erreur de l'API.
// validationErrors n'apparait dans le JSON que s'il n'est pas null.
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiErrorResponse(
        LocalDateTime timestamp,
        int status,
        String error,
        String message,
        String path,
        Map<String, String> validationErrors
) {
}