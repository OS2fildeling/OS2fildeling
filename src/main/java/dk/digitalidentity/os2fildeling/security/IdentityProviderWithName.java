package dk.digitalidentity.os2fildeling.security;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import org.springframework.data.annotation.Transient;

import dk.digitalidentity.saml.interfaces.IdentityProvider;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class IdentityProviderWithName extends IdentityProvider {
	private String name;

	@Override
	@Transient
	public String getLoginId() {
		return Base64.getEncoder().encodeToString(super.getEntityId().getBytes(StandardCharsets.UTF_8));
	}
}
