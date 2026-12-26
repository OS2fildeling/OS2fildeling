package dk.digitalidentity.os2fildeling.dao.audit;

public enum AuditLogUserType {
    BORGER("Borger"),
    VIRKSOMHED("Virksomhed"),
    MYNDIGHED("Myndighed"),
    SYSTEM("System");

    private final String displayName;

    AuditLogUserType(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
