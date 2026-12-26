package dk.digitalidentity.os2fildeling.controller.mvc;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import dk.digitalidentity.os2fildeling.security.IdentityProviderProvider;
import dk.digitalidentity.os2fildeling.security.NoRoleRequired;
import lombok.RequiredArgsConstructor;

@Controller
@NoRoleRequired
@RequiredArgsConstructor
public class IdpDiscoveryController {
	private final IdentityProviderProvider identityProviderProvider;

	@GetMapping("/discovery")
	public String discovery(Model model) {

		model.addAttribute("identityProviders", identityProviderProvider.getIdentityProviders());

		return "discovery";
	}
}
