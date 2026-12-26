package dk.digitalidentity.os2fildeling.security;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;

import org.springframework.security.access.prepost.PreAuthorize;

/**
 * Requires authentication as an Administrator or Superuser.
 * Used for audit log access and other municipality-wide operations.
 */
@Retention(RetentionPolicy.RUNTIME)
@PreAuthorize("hasAnyRole('ROLE_ADMINISTRATOR', 'ROLE_SUPERUSER')")
public @interface RequireAdminOrSuperuserRole {

}
