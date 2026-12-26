package dk.digitalidentity.os2fildeling.dao.email;

public enum EmailTemplateType {
	COMPANY_ACCESS_GRANTED(
		"Adgang tildelt (virksomhed)",
		"Adgang til mappe tildelt",
		"<p>Kære {COMPANY_NAME},</p><p>Du har fået adgang til mappen <strong>{FOLDER_NAME}</strong> i OS2fildeling.</p><p>Log ind på systemet for at se indholdet.</p><p>Med venlig hilsen<br>OS2fildeling</p>"
	),
	COMPANY_ACCESS_REVOKED(
		"Adgang fjernet (virksomhed)",
		"Adgang til mappe fjernet",
		"<p>Kære {COMPANY_NAME},</p><p>Din adgang til mappen <strong>{FOLDER_NAME}</strong> i OS2fildeling er blevet fjernet.</p><p>Med venlig hilsen<br>OS2fildeling</p>"
	),
	CITIZEN_ACCESS_GRANTED(
		"Adgang tildelt (borger)",
		"Adgang til mappe tildelt",
		"<p>Du har fået adgang til mappen <strong>{FOLDER_NAME}</strong> i OS2fildeling.</p><p>Log ind på systemet for at se indholdet.</p><p>Med venlig hilsen<br>OS2fildeling</p>"
	),
	CITIZEN_ACCESS_REVOKED(
		"Adgang fjernet (borger)",
		"Adgang til mappe fjernet",
		"<p>Din adgang til mappen <strong>{FOLDER_NAME}</strong> i OS2fildeling er blevet fjernet.</p><p>Med venlig hilsen<br>OS2fildeling</p>"
	),
	EMPLOYEE_ACCESS_GRANTED(
		"Adgang tildelt (kommunal medarbejder)",
		"Adgang til mappe tildelt",
		"<p>Du har fået adgang til mappen <strong>{FOLDER_NAME}</strong> i OS2fildeling af {AFSENDER}.</p><p>Log ind på systemet for at se indholdet.</p><p>Med venlig hilsen<br>OS2fildeling</p>"
	),
	EMPLOYEE_ACCESS_REVOKED(
		"Adgang fjernet (kommunal medarbejder)",
		"Adgang til mappe fjernet",
		"<p>Din adgang til mappen <strong>{FOLDER_NAME}</strong> i OS2fildeling er blevet fjernet af {AFSENDER}.</p><p>Med venlig hilsen<br>OS2fildeling</p>"
	);

	private final String displayName;
	private final String defaultTitle;
	private final String defaultMessage;

	EmailTemplateType(String displayName, String defaultTitle, String defaultMessage) {
		this.displayName = displayName;
		this.defaultTitle = defaultTitle;
		this.defaultMessage = defaultMessage;
	}

	public String getDisplayName() {
		return displayName;
	}

	public String getDefaultTitle() {
		return defaultTitle;
	}

	public String getDefaultMessage() {
		return defaultMessage;
	}
}
