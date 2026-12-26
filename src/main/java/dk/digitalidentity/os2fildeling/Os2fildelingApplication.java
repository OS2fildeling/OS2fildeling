package dk.digitalidentity.os2fildeling;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;

@SpringBootApplication(scanBasePackages = "dk.digitalidentity")
@EnableScheduling
@EnableMethodSecurity
public class Os2fildelingApplication {

	public static void main(String[] args) {
		SpringApplication.run(Os2fildelingApplication.class, args);
	}

}
