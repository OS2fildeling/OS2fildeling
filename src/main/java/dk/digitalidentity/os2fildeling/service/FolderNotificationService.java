package dk.digitalidentity.os2fildeling.service;

import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.util.HtmlUtils;

import dk.digitalidentity.os2fildeling.dao.email.EmailTemplate;
import dk.digitalidentity.os2fildeling.dao.email.EmailTemplateType;
import dk.digitalidentity.os2fildeling.dao.municipality.Municipality;
import dk.digitalidentity.os2fildeling.dao.municipality.MunicipalityService;
import dk.digitalidentity.os2fildeling.dao.user.User;
import dk.digitalidentity.os2fildeling.dao.user.UserService;
import dk.digitalidentity.os2fildeling.security.SecurityUtil;
import dk.digitalidentity.os2fildeling.service.eboks.EboksService;
import dk.digitalidentity.os2fildeling.service.email.EmailService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class FolderNotificationService {
	private final EmailTemplateService emailTemplateService;
	private final EmailService emailService;
	private final EboksService eboksService;
	private final MunicipalityService municipalityService;
	private final SecurityUtil securityUtil;
	private final UserService userService;

	// Company notifications (via email)

	public void sendCompanyAccessGrantedNotification(String email, String municipalityCvr, String folderName, String companyName) {
		sendEmailNotification(EmailTemplateType.COMPANY_ACCESS_GRANTED, municipalityCvr, email, folderName, companyName);
	}

	public void sendCompanyAccessRevokedNotification(String email, String municipalityCvr, String folderName, String companyName) {
		sendEmailNotification(EmailTemplateType.COMPANY_ACCESS_REVOKED, municipalityCvr, email, folderName, companyName);
	}

	// Citizen notifications (via Digital Post)

	public void sendCitizenAccessGrantedNotification(String cpr, String municipalityCvr, String folderName) {
		sendEboksNotification(EmailTemplateType.CITIZEN_ACCESS_GRANTED, cpr, municipalityCvr, folderName);
	}

	public void sendCitizenAccessRevokedNotification(String cpr, String municipalityCvr, String folderName) {
		sendEboksNotification(EmailTemplateType.CITIZEN_ACCESS_REVOKED, cpr, municipalityCvr, folderName);
	}

	// Folder owner notifications (hardcoded, no template - cannot be disabled)

	/**
	 * Tells the folder owner that a file was uploaded through a one-time link. One mail per file.
	 * Runs on the upload thread, so all values are passed in rather than read from the security context.
	 */
	public void sendFileUploadedViaLinkNotification(long folderId, String folderName, String ownerUuid, String municipalityCvr, String fileName, String uploadedByName) {
		if (!StringUtils.hasText(ownerUuid)) {
			log.warn("Folder '{}' (id {}, municipality {}) has no owner - cannot notify about '{}' uploaded via one-time link by {}",
					folderName, folderId, municipalityCvr, fileName, uploadedByName);
			return;
		}

		String email = userService.findByUuidAndCvr(ownerUuid, municipalityCvr).map(User::getEmail).orElse(null);
		if (!StringUtils.hasText(email)) {
			log.warn("No email address for owner {} of folder '{}' (id {}, municipality {}) - cannot notify about '{}' uploaded via one-time link by {}",
					ownerUuid, folderName, folderId, municipalityCvr, fileName, uploadedByName);
			return;
		}

		String subject = "Ny fil uploadet til mappen " + folderName;
		String message = "<p>Der er uploadet en ny fil til mappen <strong>" + HtmlUtils.htmlEscape(folderName) + "</strong> via et 1-gangs link.</p>"
				+ "<p>Fil: <strong>" + HtmlUtils.htmlEscape(fileName) + "</strong><br/>"
				+ "Uploadet af: <strong>" + HtmlUtils.htmlEscape(uploadedByName != null ? uploadedByName : "Ukendt") + "</strong></p>";

		boolean sent = emailService.sendMessage(email, resolveSenderName(municipalityCvr), subject, message);
		if (sent) {
			log.info("Sent upload notification for '{}' in folder '{}' (id {}, municipality {}) to owner {}", fileName, folderName, folderId, municipalityCvr, email);
		} else {
			log.warn("Failed to send upload notification for '{}' in folder '{}' (id {}, municipality {}) to owner {}", fileName, folderName, folderId, municipalityCvr, email);
		}
	}

	// Municipal employee notifications (via email) - also for employees in other municipalities.
	// The folder's municipality's template is used, as that municipality grants or removes the access.

	public void sendEmployeeAccessGrantedNotification(String email, String municipalityCvr, String folderName, String employeeName) {
		sendEmployeeNotification(EmailTemplateType.EMPLOYEE_ACCESS_GRANTED, email, municipalityCvr, folderName, employeeName);
	}

	public void sendEmployeeAccessRevokedNotification(String email, String municipalityCvr, String folderName, String employeeName) {
		sendEmployeeNotification(EmailTemplateType.EMPLOYEE_ACCESS_REVOKED, email, municipalityCvr, folderName, employeeName);
	}

	private void sendEmployeeNotification(EmailTemplateType templateType, String email, String municipalityCvr, String folderName, String employeeName) {
		// the employee templates are new - municipalities only get them when an admin opens the template page, so create
		// them (disabled) here instead of logging "template not found" on every share until then
		emailTemplateService.ensureTemplatesExistForMunicipality(municipalityCvr);

		if (!StringUtils.hasLength(email)) {
			// unlike companies, employees are expected to have an address (from FK Organisation) - only worth a warning if a mail was wanted
			boolean enabled = emailTemplateService.findByTemplateType(templateType, municipalityCvr).map(EmailTemplate::isEnabled).orElse(false);
			if (enabled) {
				log.warn("No email address for employee {} - cannot send {} notification for folder {} (municipality {})", employeeName, templateType, folderName, municipalityCvr);
			}
			return;
		}

		sendEmailNotification(templateType, municipalityCvr, email, folderName, null);
	}

	private void sendEmailNotification(EmailTemplateType templateType, String municipalityCvr, String email, String folderName, String companyName) {
		if (!StringUtils.hasLength(email)) {
			log.debug("No email address provided, skipping {} notification for folder {}", templateType, folderName);
			return;
		}

		Optional<EmailTemplate> templateOpt = emailTemplateService.findByTemplateType(templateType, municipalityCvr);
		if (templateOpt.isEmpty()) {
			log.warn("Email template not found for type {} and municipality {}", templateType, municipalityCvr);
			return;
		}

		EmailTemplate template = templateOpt.get();
		if (!template.isEnabled()) {
			log.debug("Email template {} is disabled for municipality {}, skipping notification", templateType, municipalityCvr);
			return;
		}

		String actingUserName = securityUtil.getName();
		String subject = emailTemplateService.processTemplate(template.getTitle(), folderName, companyName, actingUserName);
		String message = emailTemplateService.processTemplate(template.getMessage(), folderName, companyName, actingUserName);
		String senderName = resolveSenderName(municipalityCvr);

		boolean sent = emailService.sendMessage(email, senderName, subject, message);
		if (sent) {
			log.info("Sent {} notification to {} for folder {} (municipality {})", templateType, email, folderName, municipalityCvr);
		} else {
			log.warn("Failed to send {} notification to {} for folder {} (municipality {})", templateType, email, folderName, municipalityCvr);
		}
	}

	private void sendEboksNotification(EmailTemplateType templateType, String cpr, String municipalityCvr, String folderName) {
		if (!StringUtils.hasLength(cpr)) {
			log.debug("No CPR provided, skipping {} notification for folder {}", templateType, folderName);
			return;
		}

		Optional<EmailTemplate> templateOpt = emailTemplateService.findByTemplateType(templateType, municipalityCvr);
		if (templateOpt.isEmpty()) {
			log.warn("Email template not found for type {} and municipality {}", templateType, municipalityCvr);
			return;
		}

		EmailTemplate template = templateOpt.get();
		if (!template.isEnabled()) {
			log.debug("Email template {} is disabled for municipality {}, skipping notification", templateType, municipalityCvr);
			return;
		}

		String actingUserName = securityUtil.getName();
		String subject = emailTemplateService.processTemplate(template.getTitle(), folderName, null, actingUserName);
		String message = emailTemplateService.processTemplate(template.getMessage(), folderName, null, actingUserName);
		String senderName = resolveSenderName(municipalityCvr);

		EboksService.SendStatus status = eboksService.sendMessage(cpr, municipalityCvr, senderName, subject, message);
		if (status == EboksService.SendStatus.SENT) {
			log.info("Sent {} e-boks notification to CPR for folder {} (municipality {})", templateType, folderName, municipalityCvr);
		} else {
			log.warn("E-boks notification {} resulted in status {} for folder {} (municipality {})", templateType, status, folderName, municipalityCvr);
		}
	}

	private String resolveSenderName(String municipalityCvr) {
		if (municipalityCvr != null) {
			Municipality municipality = municipalityService.findByCvr(municipalityCvr);
			if (municipality != null) {
				return municipality.getName();
			}
		}
		return "OS2fildeling";
	}
}
