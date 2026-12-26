package dk.digitalidentity.os2fildeling.config.modules;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class IdentityProviders {

	// employee login
	private String employeeIdPEntityId = "https://saml.n2adgangsstyring.stoettesystemerne.dk/runtime";
	private String employeeIdPMetadata = "https://n2adgangsstyring.stoettesystemerne.dk/runtime/saml2/metadata.idp?samlprofile=nemlogin3";

	// employee login role constants
	private String employeeRoleAdministrator = "http://os2fildeling.dk/roles/usersystemrole/admin/1";
	private String employeeRoleSuperUser = "http://os2fildeling.dk/roles/usersystemrole/superuser/1";
	private String employeeRoleAccess = "http://os2fildeling.dk/roles/usersystemrole/access/1";

	// MitID login
	private String mitIdIdPEntityId = "https://saml.nemlog-in.dk";
	private String mitIdIdPMetadata = "https://www.digital-identity.dk/metadata/nemlogin3-prod-metadata.xml";
	
	// constraints for CVR users (corporate users) - implied so it is tied to the login automatically
	private String cvrConstraint = "http://os2fildeling.dk/constraints/cvr/1";
}
