package com.sellspark.SellsHRMS.security;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import com.sellspark.SellsHRMS.config.UserPrincipal;

/**
 * Phase 5.7-B3: one place that reads the logged-in user from the security
 * context. Services call this, so authorization still applies when a service
 * is reached from any controller or internal entry point.
 *
 * <p>Role model found in the existing code (this class invents nothing):
 * <ul>
 *   <li>The authority {@code SUPER_ADMIN} marks a super admin. Super admins may
 *       act on any organisation.</li>
 *   <li>The authority {@code ORG_ADMIN} marks an organisation admin. An
 *       organisation admin may act only inside their own organisation.</li>
 *   <li>Permission codes such as {@code USER_ADMIN} are also authorities.
 *       A user with {@code USER_ADMIN} may reset passwords, but only for users
 *       in their own organisation.</li>
 * </ul>
 * <p>Organisation ownership always comes from the logged-in principal
 * ({@link UserPrincipal#getOrganisationId()}). A caller-supplied
 * organisation id is never trusted.
 */
public final class CurrentUserAccess {

    /** Permission code the employee-list UI already uses for password reset. */
    public static final String PERMISSION_USER_ADMIN = "USER_ADMIN";

    private CurrentUserAccess() {
    }

    /** Returns the logged-in HRMS user, or {@code null} when no HRMS user is logged in. */
    public static UserPrincipal currentPrincipalOrNull() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            return null;
        }
        Object principal = authentication.getPrincipal();
        if (principal instanceof UserPrincipal userPrincipal) {
            return userPrincipal;
        }
        return null;
    }

    public static boolean isSuperAdmin(UserPrincipal principal) {
        return principal != null && hasAuthority(principal, "SUPER_ADMIN");
    }

    public static boolean isOrgAdmin(UserPrincipal principal) {
        return principal != null && hasAuthority(principal, "ORG_ADMIN");
    }

    public static boolean hasAuthority(UserPrincipal principal, String authority) {
        if (principal == null || authority == null) {
            return false;
        }
        if (principal.getAuthorities() != null) {
            for (GrantedAuthority granted : principal.getAuthorities()) {
                if (authority.equals(granted.getAuthority())) {
                    return true;
                }
            }
        }
        // Some logins build the principal without authorities but with a
        // systemRole field and a permission set. Read those too, so the
        // service check does not depend on how the session was built.
        if ("SUPER_ADMIN".equals(authority) && "SUPER_ADMIN".equals(principal.getSystemRole())) {
            return true;
        }
        if ("ORG_ADMIN".equals(authority) && "ORG_ADMIN".equals(principal.getSystemRole())) {
            return true;
        }
        return principal.getPermissions() != null && principal.getPermissions().contains(authority);
    }

    public static boolean hasPermissionUserAdmin(UserPrincipal principal) {
        return hasAuthority(principal, PERMISSION_USER_ADMIN);
    }

    /** True when the principal may act on {@code organisationId}. Super admins may act on any. */
    public static boolean canAccessOrganisation(UserPrincipal principal, Long organisationId) {
        if (principal == null || organisationId == null) {
            return false;
        }
        if (isSuperAdmin(principal)) {
            return true;
        }
        return organisationId.equals(principal.getOrganisationId());
    }

    /**
     * Same check as {@link #canAccessOrganisation}, but throws the standard
     * access-denied error with one fixed message when it fails.
     */
    public static void requireAccessToOrganisation(UserPrincipal principal, Long organisationId) {
        if (principal == null) {
            throw new AccessDeniedException("Access denied");
        }
        if (!canAccessOrganisation(principal, organisationId)) {
            throw new AccessDeniedException("Access denied");
        }
    }
}
