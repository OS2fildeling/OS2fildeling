package dk.digitalidentity.os2fildeling.security;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import dk.digitalidentity.os2fildeling.config.FildelingConfiguration;
import dk.digitalidentity.os2fildeling.dao.municipality.Municipality;
import dk.digitalidentity.os2fildeling.dao.municipality.MunicipalityService;
import dk.digitalidentity.os2fildeling.exception.SecurityUtilRuntimeException;
import dk.digitalidentity.saml.service.model.SamlGrantedAuthority;
import dk.digitalidentity.saml.service.model.SamlGrantedAuthority.Constraint;
import dk.digitalidentity.saml.service.model.TokenUser;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class SecurityUtil {
	public static final String ROLE_PREFIX = "ROLE_";
	private final FildelingConfiguration configuration;
	private final MunicipalityService municipalityService;

	// ========== User Type Checks ==========

	/** Check if current user is a Citizen (Borger) - authenticated via MitID Personal */
	public boolean isCitizen() {
		return hasRole(Roles.USER_TYPE_CITIZEN);
	}

	/** Check if current user is a Company (Virksomhed) - authenticated via MitID Erhverv */
	public boolean isCompany() {
		return hasRole(Roles.USER_TYPE_COMPANY);
	}

	/** Check if current user is an Authority (Myndighed) - authenticated via KOMBIT */
	public boolean isAuthority() {
		return hasRole(Roles.USER_TYPE_AUTHORITY);
	}

	// ========== Role Checks (Authority users only) ==========

	/** Check if current user has Administrator role */
	public boolean isAdmin() {
		return hasRole(Roles.ROLE_ADMINISTRATOR);
	}

	/** Check if current user has Superuser role */
	public boolean isSuperuser() {
		return hasRole(Roles.ROLE_SUPERUSER);
	}

	/** Check if current user has Access role */
	public boolean hasAccessRole() {
		return hasRole(Roles.ROLE_ACCESS);
	}

	public String getKombitUuid() {
		String userId = getUserId();
		if (userId != null) {
			return parseX509Field("Serial", userId);
		}
		return null;
	}

	public String getUserId() {
		if (!isAuthenticated()) {
			return null;
		}

		TokenUser tokenUser = getTokenUser();
		if (tokenUser != null) {
			return tokenUser.getUsername();
		}

		return null;
	}

	/**
	 * Identifier to store as the acting user on audit log entries.
	 * This returns the identifier appropriate to the user's type:
	 * - CPR for citizens
	 * - MitID UUID (principal.getName()) for companies
	 * - parsed KOMBIT UUID for authority users
	 */
	public String getAuditUserId() {
		if (!isAuthenticated()) {
			return null;
		}

		if (isCitizen()) {
			return getCpr();
		}
		if (isCompany()) {
			return getUserId();
		}
		if (isAuthority()) {
			return getKombitUuid();
		}

		return getUserId();
	}

	public String getCvr() {
		if (!isAuthenticated()) {
			return null;
		}

		return getCvr(getTokenUser());
	}

	public String getCvr(TokenUser tokenUser) {
		if (tokenUser == null) {
			return null;
		}

		// SAML format
		String cvr = tokenUser.getCvr();
		log.debug("getCvr: tokenUser.getCvr()={}", cvr);
		if (StringUtils.hasText(cvr)) {
			return cvr;
		}

		// MitID Erhverv
		if (tokenUser.getAttributes() != null) {
			log.debug("getCvr: attributes={}", tokenUser.getAttributes());
			Object mitIdCvr = tokenUser.getAttributes().get("https://data.gov.dk/model/core/eid/professional/cvr");
			if (mitIdCvr != null) {
				return mitIdCvr.toString();
			}
		} else {
			log.debug("getCvr: tokenUser.getAttributes() is null");
		}

		log.debug("getCvr: authorities={}", tokenUser.getAuthorities().stream().map(a -> a.getAuthority()).toList());
		return null;
	}

	public String getCpr() {
		if (!isAuthenticated()) {
			return null;
		}

		TokenUser tokenUser = getTokenUser();
		if (tokenUser != null && tokenUser.getAttributes() != null) {
			Object cpr = tokenUser.getAttributes().get("https://data.gov.dk/model/core/eid/cprNumber");
			if (cpr != null) {
				return cpr.toString();
			}
		}

		return null;
	}

	public String getPNummer() {
		if (!isAuthenticated()) {
			return null;
		}

		TokenUser tokenUser = getTokenUser();
		if (tokenUser != null && tokenUser.getAttributes() != null) {
			Object pNummer = tokenUser.getAttributes().get("https://data.gov.dk/model/core/eid/professional/productionUnit");
			if (pNummer != null) {
				return pNummer.toString();
			}
		}

		return null;
	}

	public String getMunicipalityName() {
		String cvr = getCvr();
		if (cvr == null) {
			return null;
		}
		Municipality municipality = municipalityService.findByCvr(cvr);
		return municipality != null ? municipality.getName() : null;
	}

	public String getName() {
		if (!isAuthenticated()) {
			return null;
		}

		TokenUser tokenUser = getTokenUser();
		if (tokenUser != null && tokenUser.getAttributes() != null) {
			// Generic "name" attribute
			Object name = tokenUser.getAttributes().get("name");
			if (name != null) {
				return name.toString();
			}

			// MitID fullName attribute
			Object fullName = tokenUser.getAttributes().get("https://data.gov.dk/model/core/eid/fullName");
			if (fullName != null) {
				return fullName.toString();
			}
		}

		// KOMBIT: parse Name= or CN= from X.509 DN
		String userId = getUserId();
		if (userId != null) {
			String parsed = parseX509Field("Name", userId);
			if (parsed == null) {
				parsed = parseX509Field("CN", userId);
			}
			if (parsed != null) {
				return parsed;
			}
		}

		return userId;
	}

	private String parseX509Field(String field, String dn) {
		int idx = dn.indexOf(field + "=");
		if (idx < 0) {
			return null;
		}
		int start = idx + field.length() + 1;
		int end = dn.indexOf(',', start);
		return end > 0 ? dn.substring(start, end) : dn.substring(start);
	}

	public String getUserIP() {
		if (RequestContextHolder.getRequestAttributes() == null) {
			return "0.0.0.0";
		}

		HttpServletRequest request = ((ServletRequestAttributes) RequestContextHolder.getRequestAttributes()).getRequest();
		String xForwardedFor = request.getHeader("X-Forwarded-For");
		if (StringUtils.hasText(xForwardedFor)) {
			return xForwardedFor.split(",")[0].trim();
		}
		return request.getRemoteAddr();
	}

	// Grant roles based on how SAML sends them to us
	public void updateTokenUser(TokenUser tokenUser) {
		List<SamlGrantedAuthority> authorities = new ArrayList<>();

		if (Objects.equals(tokenUser.getIssuer(), configuration.getIdps().getEmployeeIdPEntityId())) {
			handleInternalLogin(tokenUser, authorities);
		}
		else if (Objects.equals(tokenUser.getIssuer(), configuration.getIdps().getMitIdIdPEntityId())) {
			handleMitIdLogin(tokenUser, authorities);
		}
		else {
			throw new SecurityUtilRuntimeException("Ukendt udsteder af adgangsbillet: " + tokenUser.getIssuer());
		}

		if (authorities.isEmpty()) {
			throw new SecurityUtilRuntimeException("Ingen roller tildelt");
		}

		tokenUser.setAuthorities(authorities);
	}
	
	private void handleMitIdLogin(TokenUser tokenUser, List<SamlGrantedAuthority> authorities) {
		if (tokenUser.getAttributes() == null || tokenUser.getAttributes().isEmpty()) {
			throw new SecurityUtilRuntimeException("Ugyldig SAML token fra NemLog-in - ingen attributter");
		}
		String uuid = (String) tokenUser.getAttributes().get("https://data.gov.dk/model/core/eid/professional/uuid/persistent");
		if (StringUtils.hasText(uuid)) {
			try {
				handleMitIdProfessionalLogin(tokenUser, authorities, uuid); // MitId Erhverv
			}
			catch (SecurityUtilRuntimeException _) {
				log.warn("Bruger med UUID " + uuid + " ikke kendt i systemet");
			}
		}
		else {
			handleMitIdPersonalLogin(tokenUser, authorities); // MitId Personlig
		}
	}

	private void handleMitIdPersonalLogin(TokenUser tokenUser, List<SamlGrantedAuthority> authorities) {
		String cpr = (String) tokenUser.getAttributes().get("https://data.gov.dk/model/core/eid/cprNumber");
		if (!StringUtils.hasText(cpr)) {
			throw new SecurityUtilRuntimeException("Ugyldig SAML token fra NemLog-in - hverken cpr eller professional uuid attributter");
		}

		// TODO do some handling if we decide to keep users in db

		authorities.add(new SamlGrantedAuthority(Roles.USER_TYPE_CITIZEN));
	}

	private void handleMitIdProfessionalLogin(TokenUser tokenUser, List<SamlGrantedAuthority> authorities, String uuid) {
		String cvr = (String) tokenUser.getAttributes().get("https://data.gov.dk/model/core/eid/professional/cvr");

		tokenUser.getAttributes().get("https://data.gov.dk/model/core/eid/fullName");
		tokenUser.getAttributes().get("https://data.gov.dk/model/core/eid/email");

		// TODO ask Brian if we should store businesses
//		Business business = businessService.findBusinessByCvr(cvr);
//		if (business == null) {
//			throw new SecurityUtilRuntimeException("CVR-nummer ikke kendt i systemet. Virksomheder skal oprettes på forhånd.");
//		}

		List<Constraint> constraints = new ArrayList<>();

		// constraints on agency CVRs
		StringBuilder builder = new StringBuilder();
		if (cvr != null) {
			builder.append(cvr);
		}

		if (!builder.isEmpty()) {
			Constraint constraint = new Constraint();
			constraint.setConstraintType(configuration.getIdps().getCvrConstraint());
			constraint.setConstraintValue(builder.toString());
			constraints.add(constraint);
		}

		// handleLeaderLogin(uuid, name, mail, business);
		authorities.add(new SamlGrantedAuthority(Roles.USER_TYPE_COMPANY, constraints));
	}

	private void handleInternalLogin(TokenUser tokenUser, List<SamlGrantedAuthority> authorities) {
		final String employeeRoleAdministrator = ROLE_PREFIX + configuration.getIdps().getEmployeeRoleAdministrator();
		final String employeeRoleSuperUser = ROLE_PREFIX + configuration.getIdps().getEmployeeRoleSuperUser();
		final String employeeRoleAccess = ROLE_PREFIX + configuration.getIdps().getEmployeeRoleAccess();

		// All KOMBIT users are Authority (Myndighed) user type
		authorities.add(new SamlGrantedAuthority(Roles.USER_TYPE_AUTHORITY));

		// Map KOMBIT roles to application roles
		boolean hasApplicationRole = false;
		for (SamlGrantedAuthority authority : tokenUser.getAuthorities()) {
			if (employeeRoleAdministrator.equals(authority.getAuthority())) {
				authorities.add(new SamlGrantedAuthority(Roles.ROLE_ADMINISTRATOR, authority.getConstraints()));
				hasApplicationRole = true;
			}
			else if (employeeRoleSuperUser.equals(authority.getAuthority())) {
				authorities.add(new SamlGrantedAuthority(Roles.ROLE_SUPERUSER, authority.getConstraints()));
				hasApplicationRole = true;
			}
			else if (employeeRoleAccess.equals(authority.getAuthority())) {
				authorities.add(new SamlGrantedAuthority(Roles.ROLE_ACCESS, authority.getConstraints()));
				hasApplicationRole = true;
			}
			else {
				log.warn("Ukendt rolle fra FK Adgangsstyring ignoreret: " + authority.getAuthority());
			}
		}

		if (!hasApplicationRole) {
			throw new SecurityUtilRuntimeException("Din brugerkonto har ingen roller tildelt");
		}
	}

	private TokenUser getTokenUser() {
		if (!isAuthenticated()) {
			return null;
		}

		return (TokenUser) SecurityContextHolder.getContext().getAuthentication().getDetails();
	}
	
	private boolean isAuthenticated() {
		return SecurityContextHolder.getContext().getAuthentication() != null &&
				SecurityContextHolder.getContext().getAuthentication().getDetails() != null &&
				SecurityContextHolder.getContext().getAuthentication().getDetails() instanceof TokenUser;
	}

	private boolean hasRole(String role) {
		if (!isAuthenticated()) {
			return false;
		}

		return getTokenUser().getAuthorities().stream().anyMatch(ga -> Objects.equals(ga.getAuthority().toUpperCase(), role));
	}
	
	public HttpServletRequest getServletRequest() {
		if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes) {
			return attributes.getRequest();
		}

		return null;
	}
}
