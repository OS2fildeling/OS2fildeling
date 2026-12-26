package dk.digitalidentity.os2fildeling.config.modules;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class OrganisationConfiguration {
    private boolean enabled = false;
    private String baseUrl = "http://os2sync.internal-dns.dk/api/hierarchy";
}
