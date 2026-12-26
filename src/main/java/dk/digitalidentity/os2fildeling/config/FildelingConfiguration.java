package dk.digitalidentity.os2fildeling.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import dk.digitalidentity.os2fildeling.config.modules.CprConfiguration;
import dk.digitalidentity.os2fildeling.config.modules.CvrConfiguration;
import dk.digitalidentity.os2fildeling.config.modules.EboksConfiguration;
import dk.digitalidentity.os2fildeling.config.modules.IdentityProviders;
import dk.digitalidentity.os2fildeling.config.modules.MailConfiguration;
import dk.digitalidentity.os2fildeling.config.modules.OrganisationConfiguration;
import dk.digitalidentity.os2fildeling.config.modules.S3Configuration;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "fildeling")
public class FildelingConfiguration {
	private IdentityProviders idps = new IdentityProviders();
	private CvrConfiguration cvr = new CvrConfiguration();
	private CprConfiguration cpr = new CprConfiguration();
	private EboksConfiguration eboks = new EboksConfiguration();
	private MailConfiguration email = new MailConfiguration();
	private OrganisationConfiguration organisation = new OrganisationConfiguration();
	private S3Configuration s3 = new S3Configuration();

	private long maxFileSize = 500L * 1024 * 1024; // 500MB
	private long maxFolderSize = 50L * 1024 * 1024 * 1024; // 50GB
	private boolean scheduledEnabled = false;
	private int fileRetentionDays = 30;
	private int folderLinkExpirationDays = 7;
	private String baseUrl;
}
