package tn.pfa.smart_reclamation.ai;

import java.util.*;
import org.springframework.stereotype.Component;
import tn.pfa.smart_reclamation.enums.*;

@Component
public class RuleBasedAiProvider implements AiProvider {
    private final SolutionCatalog catalog;
    public RuleBasedAiProvider(SolutionCatalog catalog) { this.catalog = catalog; }

    private static final Map<Category, Set<String>> TERMS = Map.of(
            Category.INTERNET, Set.of("internet","connexion","fibre","modem","debit","adsl","wifi"),
            Category.TELEPHONE, Set.of("telephone","telephonie","telephonique","appel","appels","ligne","sim","mobile"),
            Category.FACTURATION, Set.of("facture","factures","facturation","frais","paiement","prelevement","montant"),
            Category.RECHARGE, Set.of("recharge","recharger","solde","credit"),
            Category.ABONNEMENT, Set.of("offre","offres","abonnement","souscription","forfait","resilier"));
    static Priority severity(AnalysisInput input) {
        String text = input.subject() + " " + input.description();
        boolean interruption = text.matches(".*\\b(coupure|panne|interruption|indisponible|impossible)\\b.*")
                || text.contains("fonctionne plus");
        if (interruption && text.matches(".*\\b(tous (les )?clients|toute (la )?(region|ville))\\b.*")
                && (text.contains("totale") || text.contains("complete"))) return Priority.CRITICAL;
        if (interruption) return Priority.HIGH;
        if (text.matches(".*\\b(information|informations|renseignement)\\b.*")) return Priority.LOW;
        return Priority.MEDIUM;
    }
    static Category category(AnalysisInput input) {
        var title = Arrays.asList(input.subject().split(" "));
        var body = Arrays.asList(input.description().split(" "));
        Category best = Category.AUTRE;
        int maximum = 0;
        for (Category category : Category.values()) {
            var words = TERMS.getOrDefault(category, Set.of());
            int score = 0;
            for (String word : words) score += (title.contains(word) ? 2 : 0) + (body.contains(word) ? 1 : 0);
            if (score > maximum) { maximum = score; best = category; }
        }
        return best;
    }

    @Override public Suggestion analyze(AnalysisInput input) {
        Category best = category(input);
        Priority priority = severity(input);
        String reason = switch (priority) {
            case CRITICAL -> "Interruption totale signalée à l’échelle collective.";
            case HIGH -> "Interruption de service signalée.";
            case LOW -> "Demande de renseignements.";
            case MEDIUM -> "Traitement normal selon les indices disponibles.";
        };
        String text = input.subject() + " " + input.description();
        var keywords = TextEvidence.keywords(text);
        return new Suggestion(best, priority, reason, TextEvidence.sentiment(text, !keywords.isEmpty()), input.summary(), keywords, catalog.select(best, priority, input));
    }
}
