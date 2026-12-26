package dk.digitalidentity.os2fildeling.dao.audit;

public enum AuditLogOperation {
    // Folder operations
    FOLDER_CREATED("Mappe oprettet"),
    FOLDER_UPDATED("Mappe opdateret"),
    FOLDER_DELETED("Mappe slettet"),
    FOLDER_AUTO_DELETED("Mappe automatisk slettet"),

    // File operations
    FILE_UPLOADED("Fil uploadet"),
    FILE_DOWNLOADED("Fil downloadet"),
    FILE_DELETED("Fil slettet"),
    FILE_AUTO_DELETED("Fil automatisk slettet"),

    // Access operations (CVR)
    CVR_ACCESS_GRANTED("CVR adgang tildelt"),
    CVR_ACCESS_REVOKED("CVR adgang fjernet"),
    CVR_ACCESS_UPDATED("CVR adgangsniveau ændret"),

    // Access operations (CPR)
    CPR_ACCESS_GRANTED("CPR adgang tildelt"),
    CPR_ACCESS_REVOKED("CPR adgang fjernet"),

    // Access operations (User/colleague)
    USER_ACCESS_GRANTED("Medarbejder adgang tildelt"),
    USER_ACCESS_REVOKED("Medarbejder adgang fjernet"),
    USER_ACCESS_UPDATED("Medarbejder adgangsniveau ændret"),

    // Old per-file download links - no longer created, kept so existing audit log rows can still be read
    DOWNLOAD_TOKEN_CREATED("Engangs-download link oprettet"),
    DOWNLOAD_TOKEN_USED("Engangs-download link brugt"),

    // One-time folder links
    FOLDER_LINK_CREATED("1-gangs link oprettet"),
    FOLDER_LINK_USED("1-gangs link brugt"),
    FOLDER_LINK_DELETED("1-gangs link slettet"),

    // E-boks operations
    EBOKS_SENT("Digital Post sendt");

    private final String displayName;

    AuditLogOperation(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
