package com.freshbulk.security;

import com.freshbulk.exception.ForbiddenActionException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Convenience accessor for the authenticated FreshBulk principal.
 */
public final class SecurityUtils {

    private SecurityUtils() {
    }

    public static CustomUserDetails getCurrentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof CustomUserDetails userDetails)) {
            throw new ForbiddenActionException("Authenticated user context is unavailable");
        }
        return userDetails;
    }

    public static Long getCurrentUserId() {
        return getCurrentUser().getId();
    }

    public static boolean hasAuthority(String authority) {
        return getCurrentUser().getAuthorities().stream()
                .anyMatch(a -> authority.equals(a.getAuthority()));
    }

    public static boolean hasRole(String roleName) {
        return hasAuthority("ROLE_" + roleName);
    }

    public static boolean hasAnyRole(String... roleNames) {
        for (String r : roleNames) {
            if (hasRole(r)) {
                return true;
            }
        }
        return false;
    }
}
