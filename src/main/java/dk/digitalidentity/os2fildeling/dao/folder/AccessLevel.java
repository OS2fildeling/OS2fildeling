package dk.digitalidentity.os2fildeling.dao.folder;

public enum AccessLevel {
    READ("Læse"),
    WRITE("Skrive");

    private final String displayName;

    AccessLevel(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
