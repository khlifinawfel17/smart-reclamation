package tn.pfa.smart_reclamation.ai;

import org.junit.jupiter.api.Test;
import tn.pfa.smart_reclamation.enums.*;
import static org.junit.jupiter.api.Assertions.*;

class SentimentSummaryTest {
    private final RuleBasedAiProvider rules = new RuleBasedAiProvider(new SolutionCatalog(new tools.jackson.databind.ObjectMapper(),"ai/solutions-fr.json"));
    private Suggestion analyze(String text) { return rules.analyze(AnalysisInput.minimize("",text)); }

    @Test void frenchToneAndImpactAreIndependent() {
        assertEquals(Sentiment.POSITIVE,analyze("Merci, je suis satisfait").sentiment());
        assertEquals(Sentiment.NEUTRAL,analyze("Information sur une offre").sentiment());
        assertEquals(Sentiment.NEGATIVE,analyze("Je suis mécontant").sentiment());
        var angry = analyze("Je suis très mécontente de cette facture");
        assertEquals(Sentiment.VERY_NEGATIVE,angry.sentiment());
        assertEquals(Priority.MEDIUM,angry.priority());
        assertEquals(Sentiment.UNKNOWN,analyze("??").sentiment());
        assertEquals(Sentiment.UNKNOWN,analyze("Satisfait et mécontent").sentiment());
        assertEquals(Sentiment.NEGATIVE,analyze("Pas du tout satisfait").sentiment());
    }

    @Test void networkSpellingAndCollectiveScopeSurviveMinimization() {
        assertEquals(Category.INTERNET,analyze("Mon WI‑FI est lent.").category());
        assertEquals(Priority.CRITICAL,analyze("Panne complète pour tous les clients.").priority());
        assertEquals(Priority.HIGH,analyze("Panne complète de ma ligne.").priority());
    }

    @Test void extractsDurationAndPriorActionsWithoutPrivateText() {
        String text = "Depuis trois jours, ma connexion Internet ne fonctionne plus. "
                + "J’ai redémarré mon modem plusieurs fois et contacté le service client, mais le problème persiste. "
                + "Contact privé : alice@example.invalid. " + "texte ".repeat(200);
        var result = analyze(text);
        assertTrue(result.summary().contains("trois jours"));
        assertTrue(result.summary().contains("contacté le service client"));
        assertFalse(result.summary().contains("alice"));
        assertTrue(result.summary().length() <= 400);
        assertTrue(result.keywords().size() <= 6);
        assertTrue(analyze("Ma connexion Internet ne fonctionne plus depuis 3 jours.").summary().contains("3 jours"));
        assertNull(analyze("Ma ligne 22334455 ne fonctionne plus.").summary());
        assertNull(analyze("X").summary());
    }
}
