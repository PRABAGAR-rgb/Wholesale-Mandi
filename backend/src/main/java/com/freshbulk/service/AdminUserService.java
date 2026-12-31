package com.freshbulk.service;

import com.freshbulk.dto.admin.AdminUserDto;
import com.freshbulk.dto.admin.ApprovalDecisionRequest;
import com.freshbulk.dto.admin.CreateAdminRequest;
import com.freshbulk.dto.admin.DashboardStatsDto;
import com.freshbulk.dto.admin.DeliveryPartnerApplicationDto;
import com.freshbulk.dto.admin.SecurityAuditLogDto;
import com.freshbulk.dto.admin.SupplierApplicationDto;
import com.freshbulk.dto.admin.UpdateAccountStatusRequest;
import com.freshbulk.entity.DeliveryPartnerProfile;
import com.freshbulk.entity.Role;
import com.freshbulk.entity.SupplierProfile;
import com.freshbulk.entity.User;
import com.freshbulk.entity.UserRole;
import com.freshbulk.enums.AccountStatus;
import com.freshbulk.enums.NotificationType;
import com.freshbulk.enums.RoleName;
import com.freshbulk.enums.SecurityEventStatus;
import com.freshbulk.enums.SecurityEventType;
import com.freshbulk.enums.VerificationStatus;
import com.freshbulk.exception.BadRequestException;
import com.freshbulk.exception.DuplicateResourceException;
import com.freshbulk.exception.ForbiddenActionException;
import com.freshbulk.exception.ResourceNotFoundException;
import com.freshbulk.mapper.DtoMapper;
import com.freshbulk.repository.CustomerProfileRepository;
import com.freshbulk.repository.DeliveryPartnerProfileRepository;
import com.freshbulk.repository.RoleRepository;
import com.freshbulk.repository.SecurityAuditLogRepository;
import com.freshbulk.repository.SupplierProfileRepository;
import com.freshbulk.repository.UserRepository;
import com.freshbulk.repository.UserRoleRepository;
import com.freshbulk.util.TokenHashUtils;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Instant;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class AdminUserService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final UserRoleRepository userRoleRepository;
    private final CustomerProfileRepository customerProfileRepository;
    private final SupplierProfileRepository supplierProfileRepository;
    private final DeliveryPartnerProfileRepository deliveryPartnerProfileRepository;
    private final SecurityAuditLogRepository auditLogRepository;
    private final PasswordEncoder passwordEncoder;
    private final PasswordResetService passwordResetService;
    private final RefreshTokenService refreshTokenService;
    private final SecurityAuditService auditService;
    private final NotificationService notificationService;
    private final EmailNotificationService emailNotificationService;

    @Transactional(readOnly = true)
    public DashboardStatsDto getDashboardStats() {
        return DashboardStatsDto.builder()
                .totalCustomers(userRoleRepository.countByRoleName(RoleName.CUSTOMER))
                .totalSuppliers(userRoleRepository.countByRoleName(RoleName.SUPPLIER))
                .pendingSupplierApprovals(supplierProfileRepository.countByVerificationStatus(VerificationStatus.PENDING))
                .totalDeliveryPartners(userRoleRepository.countByRoleName(RoleName.DELIVERY_PARTNER))
                .pendingDeliveryApprovals(deliveryPartnerProfileRepository.countByVerificationStatus(VerificationStatus.PENDING))
                .activeUsers(userRepository.countByAccountStatus(AccountStatus.ACTIVE))
                .suspendedUsers(userRepository.countByAccountStatus(AccountStatus.SUSPENDED))
                .totalAdmins(userRoleRepository.countByRoleName(RoleName.ADMIN))
                .totalAuditLogs(auditLogRepository.count())
                .build();
    }

    @Transactional(readOnly = true)
    public Page<AdminUserDto> listUsers(
            String search,
            AccountStatus status,
            RoleName roleName,
            Pageable pageable
    ) {
        String normalizedSearch = StringUtils.hasText(search) ? search.trim() : null;
        return userRepository.searchUsers(normalizedSearch, status, roleName, pageable)
                .map(user -> {
                    List<RoleName> roles = userRoleRepository.findByUserIdWithRole(user.getId())
                            .stream()
                            .map(ur -> ur.getRole().getName())
                            .sorted()
                            .toList();
                    return DtoMapper.toAdminUserDto(user, roles, resolveVerificationStatus(user.getId(), roles));
                });
    }

    @Transactional(readOnly = true)
    public AdminUserDto getUserById(Long userId) {
        User user = userRepository.findByIdWithRoles(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        List<RoleName> roles = DtoMapper.extractSortedRoles(user);
        return DtoMapper.toAdminUserDto(user, roles, resolveVerificationStatus(userId, roles));
    }

    @Transactional
    public AdminUserDto updateUserStatus(
            Long targetUserId,
            UpdateAccountStatusRequest req,
            Long actorUserId,
            boolean actorIsSuperAdmin,
            HttpServletRequest httpRequest
    ) {
        User target = userRepository.findByIdWithRoles(targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        List<RoleName> targetRoles = DtoMapper.extractSortedRoles(target);

        boolean targetIsSuperAdmin = targetRoles.contains(RoleName.SUPER_ADMIN);
        boolean targetIsAdmin = targetRoles.contains(RoleName.ADMIN);

        if (!actorIsSuperAdmin && (targetIsSuperAdmin || targetIsAdmin)) {
            throw new ForbiddenActionException("You do not have permission to modify privileged accounts");
        }

        if (targetUserId.equals(actorUserId) && req.getAccountStatus() != AccountStatus.ACTIVE) {
            throw new ForbiddenActionException("You cannot suspend or deactivate your own account");
        }

        if (targetIsSuperAdmin && req.getAccountStatus() != AccountStatus.ACTIVE) {
            long activeSuperAdmins = userRoleRepository.countByRoleNameAndUserAccountStatus(
                    RoleName.SUPER_ADMIN, AccountStatus.ACTIVE);
            if (activeSuperAdmins <= 1 && target.getAccountStatus() == AccountStatus.ACTIVE) {
                throw new ForbiddenActionException("Cannot suspend or deactivate the last active Super Admin");
            }
        }

        AccountStatus previousStatus = target.getAccountStatus();
        target.setAccountStatus(req.getAccountStatus());
        target = userRepository.save(target);

        if (req.getAccountStatus() == AccountStatus.SUSPENDED
                || req.getAccountStatus() == AccountStatus.BLOCKED
                || req.getAccountStatus() == AccountStatus.INACTIVE) {
            refreshTokenService.revokeAllForUser(targetUserId);
        }

        SecurityEventType eventType = switch (req.getAccountStatus()) {
            case SUSPENDED -> SecurityEventType.ACCOUNT_SUSPENDED;
            case ACTIVE -> SecurityEventType.ACCOUNT_REACTIVATED;
            default -> SecurityEventType.ACCOUNT_STATUS_CHANGED;
        };

        String reasonSuffix = StringUtils.hasText(req.getReason()) ? " (" + req.getReason().trim() + ")" : "";
        auditService.recordEvent(
                target,
                eventType,
                SecurityEventStatus.SUCCESS,
                httpRequest,
                "Status changed from " + previousStatus + " to " + req.getAccountStatus() + " by user " + actorUserId + reasonSuffix
        );

        notificationService.notifyUser(
                target,
                "Account Status Updated",
                "Your FreshBulk account status is now " + req.getAccountStatus() + reasonSuffix,
                NotificationType.ACCOUNT_UPDATE,
                "USER",
                target.getId()
        );

        if (req.getAccountStatus() == AccountStatus.SUSPENDED
                || req.getAccountStatus() == AccountStatus.BLOCKED) {
            emailNotificationService.queueAccountSuspendedOrBlocked(
                    target,
                    req.getAccountStatus().name(),
                    req.getReason()
            );
        } else if (req.getAccountStatus() == AccountStatus.ACTIVE && previousStatus != AccountStatus.ACTIVE) {
            emailNotificationService.queueAccountReactivated(target);
        }

        return DtoMapper.toAdminUserDto(target, targetRoles, resolveVerificationStatus(targetUserId, targetRoles));
    }

    @Transactional(readOnly = true)
    public Page<SupplierApplicationDto> getPendingSuppliers(Pageable pageable) {
        return supplierProfileRepository.findByVerificationStatus(VerificationStatus.PENDING, pageable)
                .map(DtoMapper::toSupplierApplicationDto);
    }

    @Transactional
    public SupplierApplicationDto approveSupplier(
            Long supplierProfileId,
            ApprovalDecisionRequest req,
            Long actorId,
            HttpServletRequest httpRequest
    ) {
        SupplierProfile sp = supplierProfileRepository.findById(supplierProfileId)
                .orElseThrow(() -> new ResourceNotFoundException("Supplier application not found"));
        User user = sp.getUser();

        if (!user.isEmailVerified()) {
            throw new BadRequestException("Supplier must verify their email address before approval");
        }

        sp.setVerificationStatus(VerificationStatus.APPROVED);
        sp.setRejectionReason(null);
        sp = supplierProfileRepository.save(sp);

        user.setAccountStatus(AccountStatus.ACTIVE);
        userRepository.save(user);

        notificationService.notifyUser(
                user,
                "Supplier Account Approved",
                "Your FreshBulk supplier account has been approved. You can now sign in.",
                NotificationType.ACCOUNT_UPDATE,
                "SUPPLIER_PROFILE",
                sp.getId()
        );

        auditService.recordEvent(
                user,
                SecurityEventType.SUPPLIER_APPROVED,
                SecurityEventStatus.SUCCESS,
                httpRequest,
                "Supplier profile " + sp.getId() + " approved by admin " + actorId
        );

        emailNotificationService.queueSupplierApproved(user, sp.getSupplierName());

        return DtoMapper.toSupplierApplicationDto(sp);
    }

    @Transactional
    public SupplierApplicationDto rejectSupplier(
            Long supplierProfileId,
            ApprovalDecisionRequest req,
            Long actorId,
            HttpServletRequest httpRequest
    ) {
        if (req == null || !StringUtils.hasText(req.getReason())) {
            throw new BadRequestException("A rejection reason is required");
        }
        SupplierProfile sp = supplierProfileRepository.findById(supplierProfileId)
                .orElseThrow(() -> new ResourceNotFoundException("Supplier application not found"));
        User user = sp.getUser();

        sp.setVerificationStatus(VerificationStatus.REJECTED);
        sp.setRejectionReason(req.getReason().trim());
        sp = supplierProfileRepository.save(sp);

        user.setAccountStatus(AccountStatus.INACTIVE);
        userRepository.save(user);
        refreshTokenService.revokeAllForUser(user.getId());

        notificationService.notifyUser(
                user,
                "Supplier Application Rejected",
                "Your supplier application was rejected: " + sp.getRejectionReason(),
                NotificationType.ACCOUNT_UPDATE,
                "SUPPLIER_PROFILE",
                sp.getId()
        );

        auditService.recordEvent(
                user,
                SecurityEventType.SUPPLIER_REJECTED,
                SecurityEventStatus.SUCCESS,
                httpRequest,
                "Supplier profile " + sp.getId() + " rejected by admin " + actorId
        );

        emailNotificationService.queueSupplierRejected(user, sp.getRejectionReason());

        return DtoMapper.toSupplierApplicationDto(sp);
    }

    @Transactional(readOnly = true)
    public Page<DeliveryPartnerApplicationDto> getPendingDeliveryPartners(Pageable pageable) {
        return deliveryPartnerProfileRepository.findByVerificationStatus(VerificationStatus.PENDING, pageable)
                .map(DtoMapper::toDeliveryApplicationDto);
    }

    @Transactional
    public DeliveryPartnerApplicationDto approveDeliveryPartner(
            Long profileId,
            ApprovalDecisionRequest req,
            Long actorId,
            HttpServletRequest httpRequest
    ) {
        DeliveryPartnerProfile dp = deliveryPartnerProfileRepository.findById(profileId)
                .orElseThrow(() -> new ResourceNotFoundException("Delivery partner application not found"));
        User user = dp.getUser();

        if (!user.isEmailVerified()) {
            throw new BadRequestException("Delivery partner must verify their email address before approval");
        }

        dp.setVerificationStatus(VerificationStatus.APPROVED);
        dp.setRejectionReason(null);
        dp = deliveryPartnerProfileRepository.save(dp);

        user.setAccountStatus(AccountStatus.ACTIVE);
        userRepository.save(user);

        notificationService.notifyUser(
                user,
                "Delivery Partner Account Approved",
                "Your delivery partner account has been approved. You can now sign in.",
                NotificationType.ACCOUNT_UPDATE,
                "DELIVERY_PARTNER_PROFILE",
                dp.getId()
        );

        auditService.recordEvent(
                user,
                SecurityEventType.DELIVERY_PARTNER_APPROVED,
                SecurityEventStatus.SUCCESS,
                httpRequest,
                "Delivery partner profile " + dp.getId() + " approved by admin " + actorId
        );

        emailNotificationService.queueDeliveryPartnerApproved(user);

        return DtoMapper.toDeliveryApplicationDto(dp);
    }

    @Transactional
    public DeliveryPartnerApplicationDto rejectDeliveryPartner(
            Long profileId,
            ApprovalDecisionRequest req,
            Long actorId,
            HttpServletRequest httpRequest
    ) {
        if (req == null || !StringUtils.hasText(req.getReason())) {
            throw new BadRequestException("A rejection reason is required");
        }
        DeliveryPartnerProfile dp = deliveryPartnerProfileRepository.findById(profileId)
                .orElseThrow(() -> new ResourceNotFoundException("Delivery partner application not found"));
        User user = dp.getUser();

        dp.setVerificationStatus(VerificationStatus.REJECTED);
        dp.setRejectionReason(req.getReason().trim());
        dp = deliveryPartnerProfileRepository.save(dp);

        user.setAccountStatus(AccountStatus.INACTIVE);
        userRepository.save(user);
        refreshTokenService.revokeAllForUser(user.getId());

        notificationService.notifyUser(
                user,
                "Delivery Partner Application Rejected",
                "Your delivery partner application was rejected: " + dp.getRejectionReason(),
                NotificationType.ACCOUNT_UPDATE,
                "DELIVERY_PARTNER_PROFILE",
                dp.getId()
        );

        auditService.recordEvent(
                user,
                SecurityEventType.DELIVERY_PARTNER_REJECTED,
                SecurityEventStatus.SUCCESS,
                httpRequest,
                "Delivery partner profile " + dp.getId() + " rejected by admin " + actorId
        );

        emailNotificationService.queueDeliveryPartnerRejected(user, dp.getRejectionReason());

        return DtoMapper.toDeliveryApplicationDto(dp);
    }

    @Transactional(readOnly = true)
    public Page<AdminUserDto> listAdmins(Pageable pageable) {
        return userRoleRepository.findByRoleNameWithUser(RoleName.ADMIN, pageable)
                .map(ur -> {
                    User u = ur.getUser();
                    List<RoleName> roles = userRoleRepository.findByUserIdWithRole(u.getId())
                            .stream().map(r -> r.getRole().getName()).sorted().toList();
                    return DtoMapper.toAdminUserDto(u, roles, null);
                });
    }

    @Transactional
    public AdminUserDto createAdminInvitation(
            CreateAdminRequest req,
            Long actorId,
            HttpServletRequest httpRequest
    ) {
        String email = req.getEmail().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmail(email)) {
            throw new DuplicateResourceException("An account with this email address already exists");
        }

        Role adminRole = roleRepository.findByName(RoleName.ADMIN)
                .orElseThrow(() -> new IllegalStateException("ADMIN role is missing"));

        User adminUser = new User();
        adminUser.setFullName(req.getFullName().trim());
        adminUser.setEmail(email);
        adminUser.setPhoneNumber(req.getPhoneNumber().trim());
        // Unusable random secret until invited administrator sets their own password via single-use activation link
        adminUser.setPasswordHash(passwordEncoder.encode(TokenHashUtils.generateOpaqueToken(48)));
        adminUser.setAccountStatus(AccountStatus.PENDING);
        adminUser.setEmailVerified(false);
        adminUser.setPhoneVerified(false);
        adminUser.setPasswordChangeRequired(true);
        adminUser = userRepository.save(adminUser);

        userRoleRepository.save(new UserRole(adminUser, adminRole));

        boolean mailSent = passwordResetService.createAndSendAdminActivationToken(adminUser);

        auditService.recordEvent(
                adminUser,
                SecurityEventType.ADMIN_INVITED,
                SecurityEventStatus.SUCCESS,
                httpRequest,
                "Admin invited by Super Admin " + actorId + "; activationEmailDispatched=" + mailSent
        );

        return DtoMapper.toAdminUserDto(adminUser, List.of(RoleName.ADMIN), null);
    }

    @Transactional(readOnly = true)
    public Page<SecurityAuditLogDto> searchAuditLogs(
            SecurityEventType eventType,
            Long userId,
            Instant fromDate,
            Instant toDate,
            Pageable pageable
    ) {
        return auditLogRepository.searchLogs(eventType, userId, fromDate, toDate, pageable)
                .map(DtoMapper::toAuditLogDto);
    }

    private VerificationStatus resolveVerificationStatus(Long userId, List<RoleName> roles) {
        if (roles.contains(RoleName.SUPPLIER)) {
            return supplierProfileRepository.findByUserId(userId)
                    .map(SupplierProfile::getVerificationStatus)
                    .orElse(null);
        }
        if (roles.contains(RoleName.DELIVERY_PARTNER)) {
            return deliveryPartnerProfileRepository.findByUserId(userId)
                    .map(DeliveryPartnerProfile::getVerificationStatus)
                    .orElse(null);
        }
        if (roles.contains(RoleName.CUSTOMER)) {
            return customerProfileRepository.findByUserId(userId)
                    .map(cp -> cp.getVerificationStatus())
                    .orElse(null);
        }
        return null;
    }
}
