package dk.digitalidentity.os2fildeling.service.organisation;

import dk.digitalidentity.os2fildeling.config.FildelingConfiguration;
import dk.digitalidentity.os2fildeling.dao.user.User;
import dk.digitalidentity.os2fildeling.dao.user.UserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

@Slf4j
@Service
public class OrganisationService {
	private final FildelingConfiguration configuration;
	private final RestClient restClient;
	private final UserService userService;

	public OrganisationService(FildelingConfiguration configuration, UserService userService) {
		this.configuration = configuration;
		this.userService = userService;
		
		// TODO: build as bean in configuration file
		this.restClient = RestClient.builder()
			.baseUrl(normalizeBaseUrl(configuration.getOrganisation().getBaseUrl()))
			.defaultHeader("accept", MediaType.APPLICATION_JSON_VALUE)
			.build();
	}

	public List<OrganisationEmployee> searchEmployees(String cvr, String searchTerm) {
		if (!configuration.getOrganisation().isEnabled()) {
			log.info("Organisation lookup is disabled");
			return Collections.emptyList();
		}

		if (!StringUtils.hasText(cvr) || !StringUtils.hasText(searchTerm)) {
			return Collections.emptyList();
		}

		return userService.searchByCvrAndName(cvr, searchTerm).stream()
			.map(user -> {
				OrganisationEmployee employee = new OrganisationEmployee();
				employee.setUuid(user.getUuid());
				employee.setName(user.getName());
				employee.setUserId(user.getUserId());
				employee.setEmail(user.getEmail());

				return employee;
			})
			.collect(Collectors.toList());
	}

	public void loadUsers(String cvr) {
		if (!configuration.getOrganisation().isEnabled()) {
			log.info("Not loading organisation, it is disabled!");
			return;
		}

		log.info("Fetching organisation data from STS Organisation for CVR {}", cvr);

		try {
			// Step 1: Request data generation, returns a key
			String key = restClient.get()
				.uri("")
				.header("cvr", cvr)
				.retrieve()
				.body(String.class);

			if (key == null || key.isBlank()) {
				log.error("Failed to get key from STS Organisation for CVR {}", cvr);
				return;
			}

			key = key.replace("\"", "");

			// Step 2: Poll for results (up to 15 attempts, every 30 seconds)
			STSHierarchyWrapper hierarchyWrapper = null;
			for (int i = 0; i < 15; i++) {
				Thread.sleep(30 * 1000L); // 30 seconds

				log.info("Attempt {} checking for STS data for CVR {} with key {}", i + 1, cvr, key);

				ResponseEntity<STSHierarchyWrapper> response = restClient.get()
					.uri("/{key}", key)
					.header("cvr", cvr)
					.retrieve()
					.onStatus(status -> status.value() == 404, (_, _) -> {
						// data not ready yet, continue polling
					})
					.toEntity(STSHierarchyWrapper.class);

				if (response.getStatusCode().value() == 404) {
					continue;
				}

				if (!response.getStatusCode().is2xxSuccessful()) {
					log.error("STS Organisation sync failed for CVR {}: HTTP {}", cvr, response.getStatusCode().value());
					return;
				}

				hierarchyWrapper = response.getBody();
				break;
			}

			if (hierarchyWrapper == null) {
				log.error("STS Organisation sync timed out for CVR {}", cvr);
				return;
			}

			if (hierarchyWrapper.getStatus() != 0) {
				log.error("STS Organisation sync failed for CVR {}: status {}", cvr, hierarchyWrapper.getStatus());
				return;
			}

			// Step 3: Map STS users to User entities and persist
			List<User> users = new ArrayList<>();
			if (hierarchyWrapper.getResult() != null && hierarchyWrapper.getResult().getUsers() != null) {
				for (STSUser stsUser : hierarchyWrapper.getResult().getUsers()) {
					User user = new User();
					user.setUuid(stsUser.getUuid());
					user.setName(stsUser.getName());
					user.setUserId(stsUser.getUserId());
					user.setEmail(stsUser.getEmail());
					user.setCvr(cvr);
					users.add(user);
				}
			}

			// create, update, delete
			int created = 0, updated = 0, deleted = 0;
			List<User> existingUsers = userService.findByCvr(cvr);
			for (User user : users) {
				boolean found = false;
				
				for (User existingUser : existingUsers) {
					if (Objects.equals(existingUser.getUuid(), user.getUuid())) {
						found = true;
						
						if (!Objects.equals(user.getName(), existingUser.getName()) || !Objects.equals(user.getEmail(), existingUser.getEmail())) {
							existingUser.setName(user.getName());
							existingUser.setEmail(user.getEmail());
							updated++;
							userService.save(existingUser);
						}

						break;
					}
				}
				
				if (!found) {
					created++;
					userService.save(user);
				}
			}
			
			for (User existingUser : existingUsers) {
				boolean found = false;

				for (User user : users) {
					if (Objects.equals(existingUser.getUuid(), user.getUuid())) {
						found = true;
						break;
					}
				}
				
				
				if (!found) {
					deleted++;
					userService.delete(existingUser);
				}
			}

			log.info("Created {} users, updated {} users and deleted {} users from STS Organisation for CVR {}", created, updated, deleted, cvr);

		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			log.warn("STS Organisation sync interrupted for CVR {}", cvr);
		}
		catch (Exception ex) {
			log.warn("Failed to load users from STS Organisation for CVR {}: {}", cvr, ex.getMessage());
		}
	}

	private String normalizeBaseUrl(String baseUrl) {
		if (baseUrl == null) {
			return "";
		}

		return baseUrl.endsWith("/") ? baseUrl : baseUrl + "/";
	}
}
