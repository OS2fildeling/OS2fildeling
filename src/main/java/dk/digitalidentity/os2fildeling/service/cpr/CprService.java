package dk.digitalidentity.os2fildeling.service.cpr;

import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import dk.digitalidentity.os2fildeling.config.FildelingConfiguration;
import dk.digitalidentity.os2fildeling.security.SecurityUtil;
import dk.digitalidentity.os2fildeling.util.CprUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class CprService {

	private final FildelingConfiguration configuration;
	private final SecurityUtil securityUtil;

	public CprLookupDto cprLookup(String cpr) {
		if (!validCpr(cpr)) {
			return null;
		}
		
		if (!configuration.getCpr().isDev()) {
			var restTemplate = new RestTemplate();

			String cprResourceUrl = configuration.getCpr().getUrl();
			if (!cprResourceUrl.endsWith("/")) {
				cprResourceUrl += "/";
			}
			cprResourceUrl += "api/person?cpr=" + cpr + "&cvr=" + securityUtil.getCvr();

			try {
				ResponseEntity<CPRServiceLookupDTO> response = restTemplate.getForEntity(cprResourceUrl, CPRServiceLookupDTO.class);
				CPRServiceLookupDTO dto = response.getBody();
				CprLookupDto result = null;
				if (dto != null) {
					result = new CprLookupDto();
					// Name
					result.setName(dto.getFirstname());
					result.setSurname(dto.getLastname());
					result.setCpr(cpr);
				}

				return result;
			}
			catch (RestClientException ex) {
				log.warn("Failed to lookup: " + CprUtil.mask(cpr), ex);

				return null;
			}
		}
		else {
			CprLookupDto result = new CprLookupDto();
			// Name
			result.setName("Hans");
			result.setSurname("Petersen");
			result.setCpr(cpr);

			return result;
		}
	}

	private boolean validCpr(String cpr) {
		if (cpr == null || cpr.length() != 10) {
			return false;
		}

		for (char c : cpr.toCharArray()) {
			if (!Character.isDigit(c)) {
				return false;
			}
		}

		int days = Integer.parseInt(cpr.substring(0, 2));
		int month = Integer.parseInt(cpr.substring(2, 4));

		if (days < 1 || days > 31) {
			return false;
		}

		if (month < 1 || month > 12) {
			return false;
		}

		return true;
	}
}