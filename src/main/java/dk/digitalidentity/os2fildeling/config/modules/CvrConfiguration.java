package dk.digitalidentity.os2fildeling.config.modules;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CvrConfiguration {
    private boolean enabled = false;
    private String baseUrl = "https://datafordeler.digital-identity.dk/proxy";
    private String apiKey;
}
