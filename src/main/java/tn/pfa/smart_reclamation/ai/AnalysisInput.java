package tn.pfa.smart_reclamation.ai;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

public record AnalysisInput(String subject, String description, String summary) {
    // Seuls des termes métier connus quittent le service. L'ordre conserve les négations et les durées.
    private static final Set<String> WORDS = Set.copyOf(Arrays.asList(("""
            internet connexion fibre modem debit adsl wifi reseau mobile carte sim appel appels telephonique telephone telephonie ligne
            facture factures facturation frais paiement montant prelevement incorrect supplementaires comprends pas derniere
            recharge recharger solde credit forfait abonnement offre offres resilier souscription information informations renseignement
            coupure coupures coupe coupee panne interruption totale total complete complet impossible sans indisponible indisponibles
            ne fonctionne fonctionne plus aucun aucune depuis hier jour jours heures plusieurs trois deux semaine semaines
            urgence urgent critique collectif collective generale general dans region quartier ville tous clients toute zone
            redemarrage redemarrages lent lente lenteur instable intermittent intermittente baisse souhaite demande concerne
            satisfait satisfaite content contente merci excellent excellente ravi ravie mecontent mecontente mecontant mecontante
            insatisfait insatisfaite decu decue inadmissible inacceptable tres vraiment extremement fortement jamais tout
            je suis ma mon mes la le les depuis j ai a au plusieurs fois contacte redemarre client mais le probleme persiste
            derniere contient supplementaires que comprends souhaite obtenir des nouvelles cela et ce n est c toujours actuellement
            frustre frustree furieux furieuse scandaleux scandaleuse deplorable satisfait satisfaction
            concernant support appele appelee redemarrage eteint rallume branche debranche verifie deja encore reinitialise
            quatre cinq six sept huit neuf dix minute minutes mois reponse repondu assistance apres avant par pour
            de des du en une un et sur service services technique malgre toujours passer obtenir nouvelles
            """).strip().split("\\s+")));
    public static AnalysisInput minimize(String subject, String description) {
        return new AnalysisInput(terms(subject), terms(description), TextEvidence.summary(subject, description));
    }
    static boolean allowedWord(String word) { return WORDS.contains(word); }
    static String normalize(String value) {
        return Normalizer.normalize(value.toLowerCase(java.util.Locale.ROOT), Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "");
    }
    private static String terms(String value) {
        return Arrays.stream(normalize(value).replaceAll("\\bwi[-‑]fi\\b", "wifi").split("[^a-z]+")).filter(WORDS::contains).limit(160)
                .collect(Collectors.joining(" "));
    }
}
