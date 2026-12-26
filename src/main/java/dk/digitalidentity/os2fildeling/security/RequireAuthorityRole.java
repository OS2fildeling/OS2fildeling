package dk.digitalidentity.os2fildeling.security;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;

import org.springframework.security.access.prepost.PreAuthorize;

/**
 * Requires authentication as an Authority (Myndighed) user with any role.
 * This annotation allows access for:
 * - Administrator (ROLE_ADMINISTRATOR)
 * - Superuser (ROLE_SUPERUSER)
 * - Access (ROLE_ACCESS)
 */
@Retention(RetentionPolicy.RUNTIME)
@PreAuthorize("hasAnyRole('ROLE_ADMINISTRATOR', 'ROLE_SUPERUSER', 'ROLE_ACCESS')")
public @interface RequireAuthorityRole {

}
