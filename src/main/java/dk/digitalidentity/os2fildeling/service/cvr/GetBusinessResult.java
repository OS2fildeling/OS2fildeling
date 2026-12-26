package dk.digitalidentity.os2fildeling.service.cvr;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class GetBusinessResult {
    private Virksomhed virksomhed;
    private VirksomhedsNavn virksomhedsnavn;
}
