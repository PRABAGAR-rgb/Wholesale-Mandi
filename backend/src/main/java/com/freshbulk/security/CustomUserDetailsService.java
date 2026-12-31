package com.freshbulk.security;

import com.freshbulk.entity.DeliveryPartnerProfile;
import com.freshbulk.entity.SupplierProfile;
import com.freshbulk.entity.User;
import com.freshbulk.enums.AccountStatus;
import com.freshbulk.enums.PermissionName;
import com.freshbulk.enums.RoleName;
import com.freshbulk.enums.VerificationStatus;
import com.freshbulk.repository.DeliveryPartnerProfileRepository;
import com.freshbulk.repository.SupplierProfileRepository;
import com.freshbulk.repository.UserRepository;
import com.freshbulk.service.PermissionService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * Loads live user details, roles, database permissions, account status, and
 * supplier/delivery approval flags from MySQL.
 */
@Service
@RequiredArgsConstructor
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;
    private final SupplierProfileRepository supplierProfileRepository;
    private final DeliveryPartnerProfileRepository deliveryPartnerProfileRepository;
    private final PermissionService permissionService;

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        if (email == null) {
            throw new UsernameNotFoundException("Email must not be null");
        }
        String normalized = email.trim().toLowerCase(Locale.ROOT);
        User user = userRepository.findByEmailWithRoles(normalized)
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));
        return buildUserDetails(user);
    }

    @Transactional(readOnly = true)
    public CustomUserDetails loadUserById(Long userId) {
        User user = userRepository.findByIdWithRoles(userId)
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));
        return buildUserDetails(user);
    }

    private CustomUserDetails buildUserDetails(User user) {
        Set<RoleName> roles = new HashSet<>();
        Set<GrantedAuthority> authorities = new HashSet<>();

        user.getUserRoles().forEach(ur -> {
            RoleName roleName = ur.getRole().getName();
            roles.add(roleName);
            authorities.add(new SimpleGrantedAuthority("ROLE_" + roleName.name()));
        });

        boolean supplierApproved = false;
        if (roles.contains(RoleName.SUPPLIER)) {
            supplierApproved = supplierProfileRepository.findByUserId(user.getId())
                    .map(SupplierProfile::getVerificationStatus)
                    .map(status -> status == VerificationStatus.APPROVED)
                    .orElse(false);
            if (supplierApproved && user.getAccountStatus() == AccountStatus.ACTIVE) {
                authorities.add(new SimpleGrantedAuthority("ROLE_SUPPLIER_APPROVED"));
            }
        }

        boolean deliveryApproved = false;
        if (roles.contains(RoleName.DELIVERY_PARTNER)) {
            deliveryApproved = deliveryPartnerProfileRepository.findByUserId(user.getId())
                    .map(DeliveryPartnerProfile::getVerificationStatus)
                    .map(status -> status == VerificationStatus.APPROVED)
                    .orElse(false);
            if (deliveryApproved && user.getAccountStatus() == AccountStatus.ACTIVE) {
                authorities.add(new SimpleGrantedAuthority("ROLE_DELIVERY_APPROVED"));
            }
        }

        Set<PermissionName> permissions = permissionService.resolvePermissionsForUser(
                roles,
                user.getAccountStatus(),
                supplierApproved,
                deliveryApproved
        );
        permissions.forEach(perm ->
                authorities.add(new SimpleGrantedAuthority("PERM_" + perm.name())));

        return new CustomUserDetails(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getPasswordHash(),
                user.getAccountStatus(),
                user.isEmailVerified(),
                user.getEmailVerifiedAt(),
                user.isPasswordChangeRequired(),
                roles,
                permissions,
                supplierApproved,
                deliveryApproved,
                null,
                authorities
        );
    }
}
