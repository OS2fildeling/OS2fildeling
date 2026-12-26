package dk.digitalidentity.os2fildeling.controller.mvc;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import dk.digitalidentity.os2fildeling.security.NoRoleRequired;
import dk.digitalidentity.os2fildeling.security.SecurityUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;

@Controller
@RequiredArgsConstructor
@NoRoleRequired
public class DefaultController {
	private final SecurityUtil securityUtil;

	// dashboard endpoint is just to force a login through SAML module
	@GetMapping({ "/", "/dashboard" })
	public String defaultPage(Model model, HttpServletRequest request, HttpSession session) {
		//session.removeAttribute(Constants.USER_ID); // TODO ask Brian what this is

		// Authority users (Admin, Superuser, Access) go to folder management
		if (securityUtil.isAuthority()) {
			return "redirect:/admin/folders";
		}
		// Citizens and Companies go to the folders view
		else if (securityUtil.isCitizen() || securityUtil.isCompany()) {
			return "redirect:/folders";
		}

		return "index";
	}
	
}
