package dk.digitalidentity.os2fildeling.controller.rest.dto;

public record LookupResponse(boolean found, String name, String error) {

    public static LookupResponse found(String name) {
        return new LookupResponse(true, name, null);
    }

    public static LookupResponse notFound() {
        return new LookupResponse(false, null, null);
    }

    public static LookupResponse error(String message) {
        return new LookupResponse(false, null, message);
    }
}
