package dk.digitalidentity.os2fildeling.service.cvr;

import dk.digitalidentity.os2fildeling.config.FildelingConfiguration;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.util.UriUtils;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Slf4j
@Service
public class CvrService {
	private static final int MAX_SEARCH_RESULTS = 10;
	private final FildelingConfiguration configuration;
	private final RestClient restClient;

	public CvrService(FildelingConfiguration configuration) {
		this.configuration = configuration;
		this.restClient = RestClient.builder()
			.baseUrl(normalizeBaseUrl(configuration.getCvr().getBaseUrl()))
			.defaultHeader("apiKey", configuration.getCvr().getApiKey())
			.defaultHeader("Content-Type", MediaType.APPLICATION_JSON_VALUE)
			.build();
	}

	public String getCompanyName(String cvr) {
		if (!configuration.getCvr().isEnabled()) {
			log.debug("CVR lookup is disabled");
			return null;
		}

		if (!isValidCvr(cvr)) {
			log.warn("Invalid CVR number: {}", cvr);
			return null;
		}

		try {
			GetBusinessResult result = restClient.get()
				.uri("CVR/HentCVRData/1/rest/hentVirksomhedMedCVRNummer?pCVRNummer={cvr}", cvr)
				.retrieve()
				.body(GetBusinessResult.class);

			if (result != null && result.getVirksomhedsnavn() != null) {
				return result.getVirksomhedsnavn().getVaerdi();
			}

			return null;
		} catch (RestClientException e) {
			log.warn("Failed to fetch company name for CVR {}: {}", cvr, e.getMessage());
			return null;
		}
	}

	public List<CvrSearchResult> searchByName(String name) {
		if (!configuration.getCvr().isEnabled()) {
			log.debug("CVR lookup is disabled");
			return Collections.emptyList();
		}

		if (name == null || name.isBlank()) {
			return Collections.emptyList();
		}

		try {
			String encodedName = UriUtils.encodeQueryParam(name.trim(), StandardCharsets.UTF_8);
			GetBusinessResult[] results = restClient.get()
				.uri("CVR/SoegCVRData/1/rest/soegVirksomhedMedNavn?pNavn=" + encodedName + "&pSumariske=false")
				.retrieve()
				.body(GetBusinessResult[].class);

			if (results == null) {
				return Collections.emptyList();
			}

			List<CvrSearchResult> mapped = new ArrayList<>();
			for (GetBusinessResult result : results) {
				if (result.getVirksomhed() == null || result.getVirksomhed().getCvrNummer() == null
						|| result.getVirksomhedsnavn() == null) {
					continue;
				}
				CvrSearchResult entry = new CvrSearchResult();
				entry.setCvr(result.getVirksomhed().getCvrNummer());
				entry.setName(result.getVirksomhedsnavn().getVaerdi());
				mapped.add(entry);
				if (mapped.size() >= MAX_SEARCH_RESULTS) {
					break;
				}
			}
			return mapped;
		} catch (RestClientException e) {
			log.warn("Failed to search companies by name '{}': {}", name, e.getMessage());
			return Collections.emptyList();
		}
	}

	private String normalizeBaseUrl(String baseUrl) {
		return baseUrl.endsWith("/") ? baseUrl : baseUrl + "/";
	}

	private boolean isValidCvr(String cvr) {
		if (cvr == null || cvr.length() != 8) {
			return false;
		}

		for (char c : cvr.toCharArray()) {
			if (!Character.isDigit(c)) {
				return false;
			}
		}

		return true;
	}
}
