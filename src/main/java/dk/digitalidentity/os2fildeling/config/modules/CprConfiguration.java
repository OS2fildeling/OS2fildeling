package dk.digitalidentity.os2fildeling.config.modules;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CprConfiguration {
	private String url = "http://cpr.internal-dns.dk";
	private boolean dev = false;
}
