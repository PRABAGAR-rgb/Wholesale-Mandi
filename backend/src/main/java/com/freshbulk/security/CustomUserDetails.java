package com.freshbulk.security;

import com.freshbulk.enums.AccountStatus;
import com.freshbulk.enums.PermissionName;
import com.freshbulk.enums.RoleName;
import lombok.Getter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.time.Instant;
import java.util.Collection;
import java.util.Set;

/**
 * Authenticated user principal backed by live server-side FreshBulk database state,
 * including database-resolved granular permissions and the current session identifier.
 */
@Getter
public class CustomUserDetails implements UserDetails {
    private static final long serialVersionUID = 1L;

    private final Long id;
    private final String fullName;
    private final String email;
    private final String passwordHash;
    private final AccountStatus accountStatus;
    private final boolean emailVerified;
    private final Instant emailVerifiedAt;
    private final boolean passwordChangeRequired;
    private final Set<RoleName> roles;
    private final Set<PermissionName> permissions;
    private final boolean supplierApproved;
    private final boolean deliveryPartnerApproved;
    private final String currentSessionIdentifier;
    private final Collection<? extends GrantedAuthority> authorities;

    public CustomUserDetails(
            Long id,
            String fullName,
            String email,
            String passwordHash,
            AccountStatus accountStatus,
            boolean emailVerified,
            boolean passwordChangeRequired,
            Set<RoleName> roles,
            Set<PermissionName> permissions,
            boolean supplierApproved,
            boolean deliveryPartnerApproved,
            String currentSessionIdentifier,
            Collection<? extends GrantedAuthority> authorities
    ) {
        this(id, fullName, email, passwordHash, accountStatus, emailVerified, null, passwordChangeRequired,
                roles, permissions, supplierApproved, deliveryPartnerApproved, currentSessionIdentifier, authorities);
    }

    public CustomUserDetails(
            Long id,
            String fullName,
            String email,
            String passwordHash,
            AccountStatus accountStatus,
            boolean emailVerified,
            Instant emailVerifiedAt,
            boolean passwordChangeRequired,
            Set<RoleName> roles,
            Set<PermissionName> permissions,
            boolean supplierApproved,
            boolean deliveryPartnerApproved,
            String currentSessionIdentifier,
            Collection<? extends GrantedAuthority> authorities
    ) {
        this.id = id;
        this.fullName = fullName;
        this.email = email;
        this.passwordHash = passwordHash;
        this.accountStatus = accountStatus;
        this.emailVerified = emailVerified;
        this.emailVerifiedAt = emailVerifiedAt;
        this.passwordChangeRequired = passwordChangeRequired;
        this.roles = roles;
        this.permissions = permissions;
        this.supplierApproved = supplierApproved;
        this.deliveryPartnerApproved = deliveryPartnerApproved;
        this.currentSessionIdentifier = currentSessionIdentifier;
        this.authorities = authorities;
    }

    public CustomUserDetails withSessionIdentifier(String sessionIdentifier) {
        return new CustomUserDetails(
                id,
                fullName,
                email,
                passwordHash,
                accountStatus,
                emailVerified,
                emailVerifiedAt,
                passwordChangeRequired,
                roles,
                permissions,
                supplierApproved,
                deliveryPartnerApproved,
                sessionIdentifier,
                authorities
        );
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return authorities;
    }

    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public String getUsername() {
        return email;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return true;
    }
}
