package dk.digitalidentity.os2fildeling.service.organisation;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class OrganisationEmployee {
    private String uuid;
    private String name;
    private String userId;
    private String email;
}
