package dk.digitalidentity.os2fildeling.service.cvr;

import java.util.List;

import org.springframework.stereotype.Service;

import dk.digitalidentity.os2fildeling.config.FildelingConfiguration;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
public class CvrServiceMock {

	// TODO temporary hardcoded test data - no access to the Datafordeler proxy right now
	private static final List<CvrSearchResult> TEST_COMPANIES = List.of(
			devCompany("10203040", "Nordisk Test A/S"),
			devCompany("20304050", "Testfirma Danmark ApS"),
			devCompany("30405060", "Eksempel Rådgivning ApS"),
			devCompany("40506070", "Prøve & Partner I/S"),
			devCompany("50607080", "Dansk Testservice A/S")
	);

	public CvrServiceMock(FildelingConfiguration configuration) {

	}

	public String getCompanyName(String cvr) {
		simulateNetworkDelay();
		return TEST_COMPANIES.stream()
			.filter(c -> c.getCvr().equals(cvr))
			.map(CvrSearchResult::getName)
			.findFirst()
			.orElse(null);
	}

	public List<CvrSearchResult> searchByName(String name) {
		if (name == null || name.isBlank()) {
			return List.of();
		}

		simulateNetworkDelay();
		String needle = name.trim().toLowerCase();
		return TEST_COMPANIES.stream()
			.filter(c -> c.getName().toLowerCase().contains(needle))
			.toList();
	}

	private static CvrSearchResult devCompany(String cvr, String name) {
		CvrSearchResult company = new CvrSearchResult();
		company.setCvr(cvr);
		company.setName(name);
		return company;
	}

	private void simulateNetworkDelay() {
		try {
			Thread.sleep(500);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}
}
