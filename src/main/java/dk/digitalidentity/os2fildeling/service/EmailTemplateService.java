package dk.digitalidentity.os2fildeling.service;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dk.digitalidentity.os2fildeling.dao.email.EmailTemplate;
import dk.digitalidentity.os2fildeling.dao.email.EmailTemplateDao;
import dk.digitalidentity.os2fildeling.dao.email.EmailTemplateType;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class EmailTemplateService {

	private final EmailTemplateDao emailTemplateDao;

	public List<EmailTemplate> findByMunicipalityCvr(String municipalityCvr) {
		return emailTemplateDao.findAllByMunicipalityCvrOrderByTemplateTypeAsc(municipalityCvr);
	}

	public Optional<EmailTemplate> findById(Long id) {
		return emailTemplateDao.findById(id);
	}

	public Optional<EmailTemplate> findByTemplateType(EmailTemplateType templateType, String municipalityCvr) {
		return emailTemplateDao.findByTemplateTypeAndMunicipalityCvr(templateType, municipalityCvr);
	}

	@Transactional
	public void ensureTemplatesExistForMunicipality(String municipalityCvr) {
		for (EmailTemplateType type : EmailTemplateType.values()) {
			if (emailTemplateDao.findByTemplateTypeAndMunicipalityCvr(type, municipalityCvr).isEmpty()) {
				EmailTemplate template = new EmailTemplate();
				template.setTemplateType(type);
				template.setMunicipalityCvr(municipalityCvr);
				template.setTitle(type.getDefaultTitle());
				template.setMessage(type.getDefaultMessage());
				template.setEnabled(false);
				emailTemplateDao.save(template);
			}
		}
	}

	@Transactional
	public EmailTemplate save(EmailTemplate template) {
		return emailTemplateDao.save(template);
	}

	public String processTemplate(String template, String folderName, String companyName, String senderName) {
		if (template == null) {
			return "";
		}
		String sender = senderName != null ? senderName : "";
		return template
				.replace("{FOLDER_NAME}", folderName != null ? folderName : "")
				.replace("{COMPANY_NAME}", companyName != null ? companyName : "")
				.replace("{AFSENDER}", sender);
	}
}
