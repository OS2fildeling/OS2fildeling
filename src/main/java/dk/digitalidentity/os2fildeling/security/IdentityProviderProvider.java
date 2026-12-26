package dk.digitalidentity.os2fildeling.security;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.springframework.stereotype.Component;

import dk.digitalidentity.os2fildeling.config.FildelingConfiguration;
import dk.digitalidentity.saml.interfaces.IdentityProvider;
import dk.digitalidentity.saml.interfaces.SamlIdentityProviderProvider;
import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class IdentityProviderProvider implements SamlIdentityProviderProvider {
	private final FildelingConfiguration configuration;
	
	// cached list of configured Identity Providers
	private List<IdentityProvider> identityProviders = new ArrayList<>();

	@Override
	public List<IdentityProvider> getIdentityProviders() {
		if (!identityProviders.isEmpty()) {
			return identityProviders;
		}

		IdentityProviderWithName employeeIdP = new IdentityProviderWithName();
		employeeIdP.setEntityId(configuration.getIdps().getEmployeeIdPEntityId());
		employeeIdP.setMetadata(configuration.getIdps().getEmployeeIdPMetadata());
		employeeIdP.setName("Medarbejder Login");

		IdentityProviderWithName mitIdIdP = new IdentityProviderWithName();
		mitIdIdP.setCvr(null);
		mitIdIdP.setEntityId(configuration.getIdps().getMitIdIdPEntityId());
		mitIdIdP.setMetadata(configuration.getIdps().getMitIdIdPMetadata());
		mitIdIdP.setName("MitID Login");

		identityProviders.add(employeeIdP);
		identityProviders.add(mitIdIdP);

		return identityProviders;
	}

	@Override
	public IdentityProvider getByEntityId(String entityId) {
		for (IdentityProvider identityProvider : identityProviders) {
			if (Objects.equals(entityId, identityProvider.getEntityId())) {
				return identityProvider;
			}
		}

		return null;
	}
}