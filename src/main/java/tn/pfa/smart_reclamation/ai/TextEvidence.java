package tn.pfa.smart_reclamation.ai;

import java.util.*;
import java.util.regex.*;
import tn.pfa.smart_reclamation.enums.Sentiment;

/** Indices français conservés dans le message minimisé et extraits destinés au personnel. */
final class TextEvidence {
    private static final Set<String> TOPICS = Set.of("internet","connexion","fibre","modem","debit","adsl","wifi","reseau",
            "mobile","sim","appel","appels","ligne","facture","frais","paiement","montant","recharge","credit","offre","offres",
            "forfait","abonnement","coupure","panne","information","service","redemarre","contacte","telephonique");
    private static final Pattern SENTENCE = Pattern.compile("[^.!?;\\r\\n]+[.!?]?");
    private static final Pattern POS = Pattern.compile("\\b(satisfait[e]?|content[e]?|merci|excellent[e]?|ravi[e]?)\\b");
    private static final Pattern NEG = Pattern.compile("\\b(mecontent[e]?|mecontant[e]?|insatisfait[e]?|decu[e]?|frustre[e]?|furieux|furieuse|scandaleux|inadmissible|inacceptable)\\b");
    private static final Pattern STRONG = Pattern.compile("\\b(tres|vraiment|extremement|fortement) (mecontent[e]?|mecontant[e]?|insatisfait[e]?|decu[e]?)\\b|\\b(furieux|furieuse|scandaleux|inadmissible|inacceptable)\\b");

    static Sentiment sentiment(String text, boolean hasTopic) {
        String norm = text.replaceAll("\\b(pas|jamais) (du tout )?(satisfait[e]?|content[e]?)\\b","mecontent")
                .replaceAll("\\bpas (mecontent[e]?|insatisfait[e]?)\\b","satisfait");
        boolean positive = POS.matcher(norm).find(), negative = NEG.matcher(norm).find();
        if (positive && negative) return Sentiment.UNKNOWN;
        if (STRONG.matcher(norm).find()) return Sentiment.VERY_NEGATIVE;
        if (negative) return Sentiment.NEGATIVE;
        if (positive) return Sentiment.POSITIVE;
        return hasTopic ? Sentiment.NEUTRAL : Sentiment.UNKNOWN;
    }

    static List<String> keywords(String terms) {
        return Arrays.stream(terms.split(" ")).filter(TOPICS::contains).distinct().limit(6).toList();
    }

    static String summary(String title, String description) {
        var excerpts = new LinkedHashSet<String>();
        collect(description, excerpts);
        if (excerpts.isEmpty()) collect(title, excerpts);
        if (excerpts.isEmpty()) return null;
        return "Le client indique : " + String.join(" ", excerpts);
    }

    private static void collect(String original, Set<String> excerpts) {
        var matcher = SENTENCE.matcher(original);
        while (matcher.find() && excerpts.size() < 2) {
            String phrase = matcher.group().strip();
            // Seuls les petits nombres décrivant une durée sont autorisés dans un extrait.
            String checked = phrase.replaceAll("(?iu)\\b[0-9]{1,3}(?= +(minutes?|heures?|jours?|semaines?|mois)\\b)", "deux");
            if (phrase.length() < 8 || phrase.length() > 180 || !checked.matches("[\\p{L} ’',?!.-]+")) continue;
            String[] words = AnalysisInput.normalize(checked).split("[^a-z]+");
            if (words.length < 2 || !Arrays.stream(words).allMatch(AnalysisInput::allowedWord)
                    || Arrays.stream(words).noneMatch(TOPICS::contains)) continue;
            excerpts.add("« " + phrase + " »");
        }
    }
}
