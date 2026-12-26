package dk.digitalidentity.os2fildeling.security;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;

import org.springframework.security.access.prepost.PreAuthorize;

/**
 * Requires authentication with any valid user type or authority role.
 * This annotation allows access for:
 * - Citizens (Borgere) - USER_TYPE_CITIZEN
 * - Companies (Virksomheder) - USER_TYPE_COMPANY
 * - Authorities (Myndigheder) - USER_TYPE_AUTHORITY with any role
 */
@Retention(RetentionPolicy.RUNTIME)
@PreAuthorize("hasAnyAuthority('USER_TYPE_CITIZEN', 'USER_TYPE_COMPANY', 'USER_TYPE_AUTHORITY', 'ROLE_ADMINISTRATOR', 'ROLE_SUPERUSER', 'ROLE_ACCESS')")
public @interface RequireAnyRole {

}
