package tn.pfa.smart_reclamation.service;

import java.security.SecureRandom;
import java.time.LocalDate;

import org.springframework.stereotype.Component;

import tn.pfa.smart_reclamation.repository.ReclamationRepository;

// Genere des references lisibles, par exemple REC-2026-K7M2XQ9P4V6C8D3A.
@Component
public class ReclamationReferenceGenerator {

    // Sans I, O, 0 et 1 pour eviter les confusions a la lecture
    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int SUFFIX_LENGTH = 16;
    private static final int MAX_ATTEMPTS = 10;

    private final SecureRandom random = new SecureRandom();
    private final ReclamationRepository reclamationRepository;

    public ReclamationReferenceGenerator(ReclamationRepository reclamationRepository) {
        this.reclamationRepository = reclamationRepository;
    }

    public String generate() {
        int year = LocalDate.now().getYear();
        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
            String reference = "REC-" + year + "-" + randomSuffix();
            // En cas de collision avec une reference existante, on retire une nouvelle valeur
            if (!reclamationRepository.existsByReference(reference)) {
                return reference;
            }
        }
        throw new IllegalStateException("Impossible de générer une référence unique");
    }

    private String randomSuffix() {
        StringBuilder suffix = new StringBuilder(SUFFIX_LENGTH);
        for (int i = 0; i < SUFFIX_LENGTH; i++) {
            suffix.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        }
        return suffix.toString();
    }
}
