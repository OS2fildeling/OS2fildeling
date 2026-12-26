package dk.digitalidentity.os2fildeling.service.cvr;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class Virksomhed {
    @JsonProperty("CVRNummer")
    private String cvrNummer;
}
