package dk.digitalidentity.os2fildeling.config.modules;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class MailConfiguration {
	private boolean enabled = false;

	private String from = "no-reply@os2fildeling.dk";
	private String username;
	private String password;
	private String host;
}