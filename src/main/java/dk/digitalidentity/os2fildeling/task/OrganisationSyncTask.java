package dk.digitalidentity.os2fildeling.task;

import dk.digitalidentity.os2fildeling.config.FildelingConfiguration;
import dk.digitalidentity.os2fildeling.dao.municipality.Municipality;
import dk.digitalidentity.os2fildeling.dao.municipality.MunicipalityService;
import dk.digitalidentity.os2fildeling.service.organisation.OrganisationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class OrganisationSyncTask {
	private final FildelingConfiguration configuration;
	private final MunicipalityService municipalityService;
	private final OrganisationService organisationService;

	@Scheduled(cron = "${fildeling.organisation-sync-cron:0 0 4 * * *}") // daily sync
	@Scheduled(initialDelay = 5 * 1000, fixedDelay = Long.MAX_VALUE)     // run on startup to ensure we have data on new municipalities
	public void syncOrganisations() {
		if (!configuration.isScheduledEnabled() || !configuration.getOrganisation().isEnabled()) {
			return;
		}

		List<Municipality> municipalities = municipalityService.findAll();
		log.info("Starting STS Organisation sync for {} municipalities", municipalities.size());

		for (Municipality municipality : municipalities) {
			if (municipality.isDisabled()) {
				continue;
			}

			try {
				organisationService.loadUsers(municipality.getCvr());
			}
			catch (Exception ex) {
				log.error("Failed to sync organisation for municipality {} (CVR: {})", municipality.getName(), municipality.getCvr(), ex);
			}
		}

		log.info("STS Organisation sync completed");
	}
}
