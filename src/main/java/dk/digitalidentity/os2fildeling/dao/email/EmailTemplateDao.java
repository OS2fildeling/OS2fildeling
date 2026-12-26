package dk.digitalidentity.os2fildeling.dao.email;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface EmailTemplateDao extends JpaRepository<EmailTemplate, Long> {
	List<EmailTemplate> findAllByMunicipalityCvrOrderByTemplateTypeAsc(String municipalityCvr);
	Optional<EmailTemplate> findByTemplateTypeAndMunicipalityCvr(EmailTemplateType templateType, String municipalityCvr);
}
