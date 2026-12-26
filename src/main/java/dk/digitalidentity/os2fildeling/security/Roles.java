package dk.digitalidentity.os2fildeling.security;

/**
 * Defines User Types and Roles
 *
 * USER TYPES (determined by authentication source):
 * - CITIZEN (Borger): Authenticated via MitID Personal, identified by CPR
 * - COMPANY (Virksomhed): Authenticated via MitID Erhverv, identified by CVR
 * - AUTHORITY (Myndighed): Authenticated via KOMBIT/FK Adgangsstyring
 *
 * ROLES (only applicable to AUTHORITY users):
 * - ACCESS (Adgang): Can only access own folders or explicitly shared folders
 * - SUPERUSER (Superbruger): Full access to all folders in own municipality
 * - ADMINISTRATOR: System configuration access (no automatic folder access)
 */
public class Roles {

	private Roles() {
	}

	// ========== USER TYPES (from authentication) ==========

	/** Borger - Citizens authenticated via MitID Personal (CPR-based) */
	public static final String USER_TYPE_CITIZEN = "USER_TYPE_CITIZEN";

	/** Virksomhed - Companies authenticated via MitID Erhverv (CVR-based) */
	public static final String USER_TYPE_COMPANY = "USER_TYPE_COMPANY";

	/** Myndighed - Authority employees authenticated via KOMBIT */
	public static final String USER_TYPE_AUTHORITY = "USER_TYPE_AUTHORITY";

	// ========== ROLES (for Authority users only) ==========

	/** Adgang - Can only access own folders or explicitly shared folders */
	public static final String ROLE_ACCESS = "ROLE_ACCESS";

	/** Superbruger - Full access to all folders in own municipality */
	public static final String ROLE_SUPERUSER = "ROLE_SUPERUSER";

	/** Administrator - System configuration access */
	public static final String ROLE_ADMINISTRATOR = "ROLE_ADMINISTRATOR";
}
