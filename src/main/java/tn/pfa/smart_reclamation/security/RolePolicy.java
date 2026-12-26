package tn.pfa.smart_reclamation.security;

/** Expressions utilisées par les méthodes métier appelées au nom d'un utilisateur. */
public final class RolePolicy {
    private static final String SELF = " and #username == authentication.name";
    public static final String CLIENT = "hasRole('CLIENT')" + SELF;
    public static final String EMPLOYEE = "hasRole('EMPLOYEE')" + SELF;
    public static final String ADMIN = "hasRole('ADMIN')" + SELF;
    public static final String STAFF = "hasAnyRole('ADMIN','EMPLOYEE')" + SELF;
    public static final String ACCOUNT = "hasAnyRole('CLIENT','EMPLOYEE','ADMIN')" + SELF;

    private RolePolicy() {}
}
