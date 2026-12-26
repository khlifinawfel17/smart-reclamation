package tn.pfa.smart_reclamation.dto;

/** Les téléphones tunisiens sont enregistrés sous leur forme nationale. */
public final class TunisianPhone {
    public static final String PATTERN = "(?:\\+216)?[0-9]{8}";
    public static final String MESSAGE = "Veuillez saisir un numéro de téléphone tunisien valide à 8 chiffres.";

    private TunisianPhone() {}

    public static String normalize(String phone) {
        // Le téléphone professionnel est facultatif.
        return phone != null && phone.startsWith("+216") ? phone.substring(4) : phone;
    }
}