package dk.digitalidentity.os2fildeling.dao.email;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "email_templates")
public class EmailTemplate {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private long id;

	@Column(nullable = false)
	private String title;

	@Column(nullable = false, columnDefinition = "MEDIUMTEXT")
	private String message;

	@Enumerated(EnumType.STRING)
	@Column(name = "template_type", nullable = false, length = 64)
	private EmailTemplateType templateType;

	@Column(nullable = false)
	private boolean enabled;

	@Column(name = "municipality_cvr", nullable = false, length = 8)
	private String municipalityCvr;
}
