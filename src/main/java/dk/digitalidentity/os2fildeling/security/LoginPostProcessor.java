package dk.digitalidentity.os2fildeling.security;

import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Component;

import dk.digitalidentity.os2fildeling.dao.municipality.Municipality;
import dk.digitalidentity.os2fildeling.dao.municipality.MunicipalityService;
import dk.digitalidentity.saml.interfaces.SamlLoginPostProcessor;
import dk.digitalidentity.saml.service.model.TokenUser;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class LoginPostProcessor implements SamlLoginPostProcessor {
	private final SecurityUtil securityUtil;
	private final MunicipalityService municipalityService;

	@Override
	public void process(TokenUser tokenUser) {		
		securityUtil.updateTokenUser(tokenUser);

		boolean municipalityLogin = tokenUser.getAuthorities().stream().anyMatch(a -> Roles.USER_TYPE_AUTHORITY.equalsIgnoreCase(a.getAuthority()));
		if (municipalityLogin) {
			String cvr = tokenUser.getCvr();
			Municipality municipality = municipalityService.findByCvr(cvr);
			if (municipality == null) {
				throw new UsernameNotFoundException("Der er ikke adgang for brugere fra CVR: " + cvr);
			}
		}
	}
}
