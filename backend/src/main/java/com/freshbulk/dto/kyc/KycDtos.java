package com.freshbulk.dto.kyc;

import com.freshbulk.enums.AccountStatus;
import com.freshbulk.enums.AvailabilityStatus;
import com.freshbulk.enums.DocumentSide;
import com.freshbulk.enums.DocumentVerificationStatus;
import com.freshbulk.enums.KycDocumentType;
import com.freshbulk.enums.KycStatus;
import com.freshbulk.enums.VerificationStatus;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class KycDtos {

    private KycDtos() {
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ProfilePhotoDto {
        private boolean hasPhoto;
        private String photoUrl;
        private String contentType;
        private long fileSize;
        private int widthPx;
        private int heightPx;
        private Instant updatedAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class KycDocumentDto {
        private Long id;
        private KycDocumentType documentType;
        private DocumentSide documentSide;
        private String maskedDocumentNumber;
        private String documentHolderName;
        private String originalFilenameSanitized;
        private String contentType;
        private long fileSize;
        private LocalDate issueDate;
        private LocalDate expiryDate;
        private DocumentVerificationStatus verificationStatus;
        private String rejectionReason;
        private String reviewerNotes;
        private String reviewedByName;
        private Instant reviewedAt;
        private Instant submittedAt;
        private Instant updatedAt;
        private String expiryWarningLevel; // NONE, EXPIRING_30, EXPIRING_15, EXPIRING_7, EXPIRED
        private Integer daysUntilExpiry;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DrivingLicenceDto {
        private String holderName;
        private String maskedLicenceNumber;
        private String issuingAuthority;
        private String issuingState;
        private LocalDate issueDate;
        private LocalDate expiryDate;
        private List<String> authorizedVehicleClasses;
        private String expiryWarningLevel;
        private Integer daysUntilExpiry;
        private Instant updatedAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class VehicleInsuranceDto {
        private String insuranceProvider;
        private String maskedPolicyNumber;
        private LocalDate policyStartDate;
        private LocalDate policyExpiryDate;
        private String coverageStatus; // VALID, EXPIRING_SOON, EXPIRED, NOT_SUBMITTED
        private Integer daysUntilExpiry;
        private Instant updatedAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class VehicleProfileExtendedDto {
        private Long deliveryPartnerId;
        private String vehicleType;
        private String vehicleNumber;
        private String vehicleOwnerName;
        private String vehicleManufacturer;
        private String vehicleModel;
        private LocalDate vehicleRegistrationDate;
        private VerificationStatus verificationStatus;
        private AvailabilityStatus availabilityStatus;
        private String serviceArea;
        private BigDecimal maxCapacityKg;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class KycHistoryItemDto {
        private Long id;
        private Long documentId;
        private KycDocumentType documentType;
        private DocumentSide documentSide;
        private String actionType;
        private DocumentVerificationStatus previousStatus;
        private DocumentVerificationStatus newStatus;
        private String reviewerName;
        private String reviewReason;
        private String reviewNotes;
        private Instant createdAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class KycProgressDto {
        private int requiredCount;
        private int submittedCount;
        private int approvedCount;
        private int pendingCount;
        private int rejectedCount;
        private int replacementRequiredCount;
        private int expiredCount;
        private int completionPercent;
        private List<KycDocumentType> requiredDocumentTypes;
        private List<KycDocumentType> missingRequiredDocumentTypes;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DeliveryPartnerKycSummaryDto {
        private Long deliveryPartnerId;
        private Long userId;
        private String fullName;
        private String email;
        private String phoneNumber;
        private String profileImageUrl;
        private AccountStatus accountStatus;
        private boolean emailVerified;
        private KycStatus overallStatus;
        private Instant submittedAt;
        private Instant verifiedAt;
        private String verifiedByName;
        private String rejectionReason;
        private Instant gracePeriodEndsAt;
        private boolean eligibleForNewAssignments;
        private String assignmentEligibilityNote;
        private String privacyNotice;
        private String verificationDisclaimer;
        private KycProgressDto progress;
        private KycPolicyDto policy;
        private VehicleProfileExtendedDto vehicleProfile;
        private DrivingLicenceDto drivingLicence;
        private VehicleInsuranceDto vehicleInsurance;
        private List<KycDocumentDto> documents;
        private List<KycHistoryItemDto> history;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AdminKycRowDto {
        private Long deliveryPartnerId;
        private Long userId;
        private String fullName;
        private String email;
        private String phoneNumber;
        private String profileImageUrl;
        private String vehicleType;
        private String vehicleNumber;
        private VerificationStatus partnerApprovalStatus;
        private KycStatus overallStatus;
        private int requiredDocumentCount;
        private int submittedDocumentCount;
        private int approvedDocumentCount;
        private int pendingDocumentCount;
        private int rejectedDocumentCount;
        private int expiringSoonCount;
        private int expiredCount;
        private Instant submittedAt;
        private Instant lastReviewedAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AdminKycDashboardStatsDto {
        private long totalDeliveryPartners;
        private long verifiedPartners;
        private long pendingVerification;
        private long incompleteKyc;
        private long rejectedOrActionRequired;
        private long expiringSoonDocuments;
        private long expiredDocuments;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class KycPolicyDto {
        private boolean requireAadhaarOrAltId;
        private boolean requirePan;
        private boolean requireDrivingLicence;
        private boolean requireVehicleRc;
        private boolean requireVehicleInsurance;
        private boolean requireKycForNewPartnerAssignment;
        private int existingPartnerGracePeriodDays;
        private int retentionDaysAfterSuperseded;
        private int retentionDaysAfterRejection;
        private Instant updatedAt;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DrivingLicenceUpdateRequest {
        @NotBlank(message = "Licence holder name is required")
        @Size(max = 150)
        private String holderName;

        @NotBlank(message = "Driving licence number is required")
        @Size(min = 5, max = 50)
        private String licenceNumber;

        @NotBlank(message = "Issuing authority is required")
        @Size(max = 120)
        private String issuingAuthority;

        @NotBlank(message = "Issuing state is required")
        @Size(max = 80)
        private String issuingState;

        @NotNull(message = "Issue date is required")
        private LocalDate issueDate;

        @NotNull(message = "Expiry date is required")
        private LocalDate expiryDate;

        @NotNull(message = "Authorized vehicle classes are required")
        private List<String> authorizedVehicleClasses;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class VehicleInsuranceUpdateRequest {
        @NotBlank(message = "Insurance provider is required")
        @Size(max = 150)
        private String insuranceProvider;

        @NotBlank(message = "Policy number is required")
        @Size(min = 4, max = 80)
        private String policyNumber;

        @NotNull(message = "Policy start date is required")
        private LocalDate policyStartDate;

        @NotNull(message = "Policy expiry date is required")
        private LocalDate policyExpiryDate;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class VehicleProfileUpdateRequest {
        @NotBlank(message = "Vehicle type is required")
        @Size(max = 60)
        private String vehicleType;

        @NotBlank(message = "Vehicle registration number is required")
        @Size(max = 30)
        private String vehicleNumber;

        @Size(max = 150)
        private String vehicleOwnerName;

        @Size(max = 100)
        private String vehicleManufacturer;

        @Size(max = 100)
        private String vehicleModel;

        private LocalDate vehicleRegistrationDate;

        @Size(max = 150)
        private String serviceArea;

        @DecimalMin("1.000")
        private BigDecimal maxCapacityKg;

        private AvailabilityStatus availabilityStatus;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DocumentReviewDecisionRequest {
        @Size(max = 500)
        private String reason;

        @Size(max = 500)
        private String reviewerNotes;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class KycPolicyUpdateRequest {
        private boolean requireAadhaarOrAltId;
        private boolean requirePan;
        private boolean requireDrivingLicence;
        private boolean requireVehicleRc;
        private boolean requireVehicleInsurance;
        private boolean requireKycForNewPartnerAssignment;
        private int existingPartnerGracePeriodDays;
        private int retentionDaysAfterSuperseded;
        private int retentionDaysAfterRejection;
    }
}
