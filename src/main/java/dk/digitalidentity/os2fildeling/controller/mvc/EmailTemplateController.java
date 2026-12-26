package dk.digitalidentity.os2fildeling.controller.mvc;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import dk.digitalidentity.os2fildeling.dao.email.EmailTemplate;
import dk.digitalidentity.os2fildeling.security.RequireAdminRole;
import dk.digitalidentity.os2fildeling.security.SecurityUtil;
import dk.digitalidentity.os2fildeling.service.EmailTemplateService;
import lombok.RequiredArgsConstructor;

@Controller
@RequiredArgsConstructor
@RequireAdminRole
@RequestMapping("/admin/email-templates")
public class EmailTemplateController {

	private final EmailTemplateService emailTemplateService;
	private final SecurityUtil securityUtil;

	@GetMapping
	public String list(Model model) {
		String cvr = securityUtil.getCvr();
		emailTemplateService.ensureTemplatesExistForMunicipality(cvr);
		model.addAttribute("templates", emailTemplateService.findByMunicipalityCvr(cvr));
		return "admin/email-templates/index";
	}

	@GetMapping("/{id}/edit")
	public String edit(@PathVariable Long id, Model model) {
		EmailTemplate template = emailTemplateService.findById(id)
				.orElseThrow(() -> new IllegalArgumentException("Template not found: " + id));
		assertAccess(template);
		model.addAttribute("template", template);
		return "admin/email-templates/edit";
	}

	@PostMapping("/{id}/edit")
	public String update(@PathVariable Long id,
			@RequestParam String title,
			@RequestParam String message,
			@RequestParam(defaultValue = "false") boolean enabled,
			RedirectAttributes redirectAttributes) {

		EmailTemplate template = emailTemplateService.findById(id)
				.orElseThrow(() -> new IllegalArgumentException("Template not found: " + id));
		assertAccess(template);

		template.setTitle(title);
		template.setMessage(message);
		template.setEnabled(enabled);
		emailTemplateService.save(template);

		redirectAttributes.addFlashAttribute("success", "Skabelonen er opdateret");
		return "redirect:/admin/email-templates";
	}

	private void assertAccess(EmailTemplate template) {
		String cvr = securityUtil.getCvr();
		if (!cvr.equals(template.getMunicipalityCvr())) {
			throw new IllegalArgumentException("Ingen adgang til denne skabelon");
		}
	}
}
