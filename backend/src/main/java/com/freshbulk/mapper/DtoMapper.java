package com.freshbulk.mapper;

import com.freshbulk.dto.address.AddressDto;
import com.freshbulk.dto.admin.AdminUserDto;
import com.freshbulk.dto.admin.DeliveryPartnerApplicationDto;
import com.freshbulk.dto.admin.SecurityAuditLogDto;
import com.freshbulk.dto.admin.SupplierApplicationDto;
import com.freshbulk.dto.auth.AuthUserDto;
import com.freshbulk.dto.auth.SessionDto;
import com.freshbulk.dto.notification.NotificationDto;
import com.freshbulk.dto.profile.BusinessProfileDto;
import com.freshbulk.dto.user.UserProfileDto;
import com.freshbulk.entity.Address;
import com.freshbulk.entity.AuthSession;
import com.freshbulk.entity.CustomerProfile;
import com.freshbulk.entity.DeliveryPartnerProfile;
import com.freshbulk.entity.Notification;
import com.freshbulk.entity.RefreshToken;
import com.freshbulk.entity.SecurityAuditLog;
import com.freshbulk.entity.SupplierProfile;
import com.freshbulk.entity.User;
import com.freshbulk.enums.PermissionName;
import com.freshbulk.enums.RoleName;
import com.freshbulk.enums.VerificationStatus;

import java.util.Comparator;
import java.util.List;

/**
 * Pure DTO mapping helpers keeping JPA entities isolated from REST serialization.
 */
public final class DtoMapper {

    private DtoMapper() {
    }

    public static List<RoleName> extractSortedRoles(User user) {
        return user.getUserRoles().stream()
                .map(ur -> ur.getRole().getName())
                .distinct()
                .sorted(Comparator.comparing(role -> role.name()))
                .toList();
    }

    public static AuthUserDto toAuthUserDto(User user, List<RoleName> roles) {
        return toAuthUserDto(user, roles, List.of());
    }

    public static AuthUserDto toAuthUserDto(User user, List<RoleName> roles, List<PermissionName> permissions) {
        return AuthUserDto.builder()
                .id(user.getId())
                .fullName(user.getFullName())
                .email(user.getEmail())
                .profileImageUrl(user.getProfileImageUrl())
                .roles(roles)
                .permissions(permissions)
                .accountStatus(user.getAccountStatus())
                .emailVerified(user.isEmailVerified())
                .emailVerifiedAt(user.getEmailVerifiedAt())
                .phoneVerified(user.isPhoneVerified())
                .passwordChangeRequired(user.isPasswordChangeRequired())
                .build();
    }

    public static UserProfileDto toUserProfileDto(User user, List<RoleName> roles) {
        return UserProfileDto.builder()
                .id(user.getId())
                .fullName(user.getFullName())
                .email(user.getEmail())
                .phoneNumber(user.getPhoneNumber())
                .profileImageUrl(user.getProfileImageUrl())
                .accountStatus(user.getAccountStatus())
                .emailVerified(user.isEmailVerified())
                .emailVerifiedAt(user.getEmailVerifiedAt())
                .phoneVerified(user.isPhoneVerified())
                .passwordChangeRequired(user.isPasswordChangeRequired())
                .roles(roles)
                .lastLoginAt(user.getLastLoginAt())
                .createdAt(user.getCreatedAt())
                .build();
    }

    public static BusinessProfileDto toCustomerBusinessDto(CustomerProfile cp) {
        return BusinessProfileDto.builder()
                .profileCategory("CUSTOMER")
                .verificationStatus(cp.getVerificationStatus())
                .businessName(cp.getBusinessName())
                .businessType(cp.getBusinessType())
                .contactPerson(cp.getContactPerson())
                .businessPhone(cp.getBusinessPhone())
                .creditLimit(cp.getCreditLimit())
                .gstNumber(cp.getGstNumber())
                .build();
    }

    public static BusinessProfileDto toSupplierBusinessDto(SupplierProfile sp) {
        return BusinessProfileDto.builder()
                .profileCategory("SUPPLIER")
                .verificationStatus(sp.getVerificationStatus())
                .rejectionReason(sp.getRejectionReason())
                .supplierName(sp.getSupplierName())
                .farmName(sp.getFarmName())
                .businessRegistrationNumber(sp.getBusinessRegistrationNumber())
                .gstNumber(sp.getGstNumber())
                .description(sp.getDescription())
                .rating(sp.getRating())
                .build();
    }

    public static BusinessProfileDto toDeliveryBusinessDto(DeliveryPartnerProfile dpp) {
        return BusinessProfileDto.builder()
                .profileCategory("DELIVERY_PARTNER")
                .verificationStatus(dpp.getVerificationStatus())
                .rejectionReason(dpp.getRejectionReason())
                .vehicleType(dpp.getVehicleType())
                .vehicleNumber(dpp.getVehicleNumber())
                .availabilityStatus(dpp.getAvailabilityStatus())
                .build();
    }

    public static AddressDto toAddressDto(Address address) {
        return AddressDto.builder()
                .id(address.getId())
                .addressType(address.getAddressType())
                .recipientName(address.getRecipientName())
                .phoneNumber(address.getPhoneNumber())
                .addressLine1(address.getAddressLine1())
                .addressLine2(address.getAddressLine2())
                .landmark(address.getLandmark())
                .city(address.getCity())
                .district(address.getDistrict())
                .state(address.getState())
                .postalCode(address.getPostalCode())
                .country(address.getCountry())
                .latitude(address.getLatitude())
                .longitude(address.getLongitude())
                .isDefault(address.isDefault())
                .createdAt(address.getCreatedAt())
                .build();
    }

    public static SessionDto toSessionDto(RefreshToken token) {
        return SessionDto.builder()
                .id(token.getId())
                .tokenFamilyId(token.getTokenFamilyId())
                .createdAt(token.getCreatedAt())
                .lastActivityAt(token.getLastUsedAt())
                .expiresAt(token.getExpiresAt())
                .build();
    }

    public static SessionDto toSessionDto(AuthSession session, String currentSessionIdentifier) {
        return SessionDto.builder()
                .id(session.getId())
                .sessionIdentifier(session.getSessionIdentifier())
                .tokenFamilyId(session.getTokenFamilyId())
                .browserLabel(session.getBrowserLabel())
                .deviceSummary(session.getDeviceSummary())
                .status(session.getStatus())
                .current(currentSessionIdentifier != null
                        && currentSessionIdentifier.equals(session.getSessionIdentifier()))
                .createdAt(session.getCreatedAt())
                .lastActivityAt(session.getLastActivityAt())
                .expiresAt(session.getExpiresAt())
                .build();
    }

    public static NotificationDto toNotificationDto(Notification n) {
        return NotificationDto.builder()
                .id(n.getId())
                .title(n.getTitle())
                .message(n.getMessage())
                .notificationType(n.getNotificationType())
                .referenceType(n.getReferenceType())
                .referenceId(n.getReferenceId())
                .isRead(n.isRead())
                .readAt(n.getReadAt())
                .createdAt(n.getCreatedAt())
                .build();
    }

    public static AdminUserDto toAdminUserDto(User user, List<RoleName> roles, VerificationStatus verificationStatus) {
        return AdminUserDto.builder()
                .id(user.getId())
                .fullName(user.getFullName())
                .email(user.getEmail())
                .phoneNumber(user.getPhoneNumber())
                .profileImageUrl(user.getProfileImageUrl())
                .accountStatus(user.getAccountStatus())
                .emailVerified(user.isEmailVerified())
                .phoneVerified(user.isPhoneVerified())
                .passwordChangeRequired(user.isPasswordChangeRequired())
                .roles(roles)
                .businessVerificationStatus(verificationStatus)
                .lastLoginAt(user.getLastLoginAt())
                .createdAt(user.getCreatedAt())
                .build();
    }

    public static SupplierApplicationDto toSupplierApplicationDto(SupplierProfile sp) {
        User u = sp.getUser();
        return SupplierApplicationDto.builder()
                .id(sp.getId())
                .userId(u.getId())
                .fullName(u.getFullName())
                .email(u.getEmail())
                .phoneNumber(u.getPhoneNumber())
                .accountStatus(u.getAccountStatus())
                .emailVerified(u.isEmailVerified())
                .supplierName(sp.getSupplierName())
                .farmName(sp.getFarmName())
                .businessRegistrationNumber(sp.getBusinessRegistrationNumber())
                .gstNumber(sp.getGstNumber())
                .description(sp.getDescription())
                .verificationStatus(sp.getVerificationStatus())
                .rejectionReason(sp.getRejectionReason())
                .createdAt(sp.getCreatedAt())
                .build();
    }

    public static DeliveryPartnerApplicationDto toDeliveryApplicationDto(DeliveryPartnerProfile dpp) {
        User u = dpp.getUser();
        return DeliveryPartnerApplicationDto.builder()
                .id(dpp.getId())
                .userId(u.getId())
                .fullName(u.getFullName())
                .email(u.getEmail())
                .phoneNumber(u.getPhoneNumber())
                .profileImageUrl(u.getProfileImageUrl())
                .accountStatus(u.getAccountStatus())
                .emailVerified(u.isEmailVerified())
                .vehicleType(dpp.getVehicleType())
                .vehicleNumber(dpp.getVehicleNumber())
                .availabilityStatus(dpp.getAvailabilityStatus())
                .verificationStatus(dpp.getVerificationStatus())
                .rejectionReason(dpp.getRejectionReason())
                .createdAt(dpp.getCreatedAt())
                .build();
    }

    public static SecurityAuditLogDto toAuditLogDto(SecurityAuditLog log) {
        return SecurityAuditLogDto.builder()
                .id(log.getId())
                .userId(log.getUser() != null ? log.getUser().getId() : null)
                .userEmail(log.getUser() != null ? log.getUser().getEmail() : null)
                .eventType(log.getEventType())
                .eventStatus(log.getEventStatus())
                .ipAddress(log.getIpAddress())
                .userAgent(log.getUserAgent())
                .description(log.getDescription())
                .createdAt(log.getCreatedAt())
                .build();
    }
}
