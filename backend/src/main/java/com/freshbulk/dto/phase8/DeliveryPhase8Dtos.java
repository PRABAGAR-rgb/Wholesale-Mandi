package com.freshbulk.dto.phase8;

import com.freshbulk.enums.AvailabilityStatus;
import com.freshbulk.enums.CodSettlementStatus;
import com.freshbulk.enums.DeliveryFailureCategory;
import com.freshbulk.enums.DeliveryStatus;
import com.freshbulk.enums.VerificationStatus;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class DeliveryPhase8Dtos {

    private DeliveryPhase8Dtos() {}

    @Data
    @Builder
    public static class DeliveryPartnerSummaryDto {
        private Long profileId;
        private Long userId;
        private String fullName;
        private String email;
        private String phoneNumber;
        private String profileImageUrl;
        private String vehicleType;
        private String vehicleNumber;
        private String serviceArea;
        private BigDecimal maxCapacityKg;
        private AvailabilityStatus availabilityStatus;
        private VerificationStatus verificationStatus;
        private boolean active;
        private long activeDeliveriesCount;
        private long completedDeliveriesCount;
        private BigDecimal unsettledCodAmount;
    }

    @Data
    public static class UpdatePartnerOperationalRequest {
        private AvailabilityStatus availabilityStatus;
        @Size(max = 150)
        private String serviceArea;
        @DecimalMin("1.000")
        private BigDecimal maxCapacityKg;
        private Boolean active;
        @Size(max = 60)
        private String vehicleType;
        @Size(max = 30)
        private String vehicleNumber;
    }

    @Data
    public static class CalculateChargeRequest {
        @NotBlank
        private String postalCode;
        @NotNull
        @DecimalMin("0.00")
        private BigDecimal subtotal;
        private BigDecimal totalWeightKg;
        private BigDecimal distanceKm;
        private BigDecimal manualOverrideCharge;
    }

    @Data
    @Builder
    public static class DeliveryChargeCalculationDto {
        private boolean serviceable;
        private String zoneName;
        private BigDecimal calculatedCharge;
        private BigDecimal freeDeliveryThreshold;
        private String breakdown;
    }

    @Data
    public static class AssignDeliveryRequest {
        @NotNull
        private Long deliveryPartnerId;
        @Size(max = 500)
        private String reason;
        private Instant estimatedDeliveryTime;
    }

    @Data
    public static class RescheduleDeliveryRequest {
        @NotNull
        private Instant scheduledAt;
        private Long deliverySlotId;
        @NotBlank
        @Size(max = 500)
        private String reason;
    }

    @Data
    public static class UpdateDeliveryStatusRequest {
        @NotNull
        private DeliveryStatus targetStatus;
        private DeliveryFailureCategory failureCategory;
        @Size(max = 500)
        private String remarks;
    }

    @Data
    public static class LocationSubmissionRequest {
        @NotNull
        @DecimalMin("-90.0")
        @DecimalMax("90.0")
        private BigDecimal latitude;
        @NotNull
        @DecimalMin("-180.0")
        @DecimalMax("180.0")
        private BigDecimal longitude;
        private BigDecimal accuracyMeters;
    }

    @Data
    public static class VerifyDeliveryOtpRequest {
        @NotBlank
        @Size(min = 6, max = 6)
        private String otp;
        @Size(max = 150)
        private String recipientName;
        @Size(max = 500)
        private String acknowledgementNote;
    }

    @Data
    public static class AdminDeliveryOverrideRequest {
        @NotBlank
        @Size(max = 500)
        private String reason;
        @Size(max = 150)
        private String recipientName;
    }

    @Data
    public static class RecordCodCollectionRequest {
        @NotNull
        @DecimalMin("0.01")
        private BigDecimal collectedAmount;
        @Size(max = 30)
        private String collectionMethod = "CASH";
        @Size(max = 500)
        private String remarks;
    }

    @Data
    public static class CreateCodSettlementRequest {
        @NotNull
        private Long deliveryPartnerId;
        @NotNull
        @DecimalMin("0.01")
        private BigDecimal settledAmount;
        @Size(max = 30)
        private String settlementMethod = "CASH";
        @Size(max = 120)
        private String settlementReferenceExternal;
        private LocalDate settlementDate;
        @Size(max = 500)
        private String notes;
        private List<Long> codCollectionIds;
    }

    @Data
    @Builder
    public static class DeliveryLocationDto {
        private BigDecimal latitude;
        private BigDecimal longitude;
        private BigDecimal accuracyMeters;
        private Instant recordedAt;
    }

    @Data
    @Builder
    public static class DeliveryStatusHistoryDto {
        private DeliveryStatus previousStatus;
        private DeliveryStatus newStatus;
        private String actorRole;
        private String remarks;
        private Instant createdAt;
    }

    @Data
    @Builder
    public static class DeliveryDto {
        private Long id;
        private String trackingNumber;
        private Long orderId;
        private String orderNumber;
        private String orderStatus;
        private String paymentMethod;
        private String paymentStatus;
        private Long customerId;
        private String customerName;
        private String customerPhone;
        private String customerBusinessName;
        private Long deliveryPartnerId;
        private String deliveryPartnerName;
        private String deliveryPartnerPhone;
        private String vehicleInfo;
        private String deliveryZoneName;
        private String deliverySlotLabel;
        private String deliveryAddressSnapshot;
        private DeliveryStatus deliveryStatus;
        private Instant scheduledAt;
        private Instant estimatedDeliveryTime;
        private Instant assignedAt;
        private Instant acceptedAt;
        private Instant pickedUpAt;
        private Instant outFordeliveryAt;
        private Instant arrivedAt;
        private Instant deliveredAt;
        private String failedReason;
        private DeliveryFailureCategory failureCategory;
        private int deliveryAttempts;
        private BigDecimal totalPackageWeightKg;
        private BigDecimal deliveryCharge;
        private BigDecimal codExpectedAmount;
        private BigDecimal codCollectedAmount;
        private Instant codCollectedAt;
        private String recipientName;
        private String proofReference;
        private DeliveryLocationDto latestLocation;
        private List<DeliveryStatusHistoryDto> statusHistory;
    }

    @Data
    @Builder
    public static class OrderTrackingDto {
        private Long orderId;
        private String orderNumber;
        private String orderStatus;
        private String paymentStatus;
        private String deliveryTrackingNumber;
        private DeliveryStatus deliveryStatus;
        private String deliverySlotLabel;
        private Instant estimatedDeliveryTime;
        private String deliveryPartnerName;
        private String deliveryPartnerVehicle;
        private String deliveryAddressSnapshot;
        private Long invoiceId;
        private String invoiceNumber;
        private boolean otpActive;
        private Instant otpExpiresAt;
        private DeliveryLocationDto latestLocation;
        private List<DeliveryStatusHistoryDto> timeline;
    }

    @Data
    @Builder
    public static class CodCollectionDto {
        private Long id;
        private Long deliveryId;
        private String trackingNumber;
        private Long orderId;
        private String orderNumber;
        private Long deliveryPartnerId;
        private String deliveryPartnerName;
        private BigDecimal expectedAmount;
        private BigDecimal collectedAmount;
        private String collectionMethod;
        private Instant collectedAt;
        private String verificationStatus;
        private boolean settled;
    }

    @Data
    @Builder
    public static class CodSettlementDto {
        private Long id;
        private String settlementReference;
        private Long deliveryPartnerId;
        private String deliveryPartnerName;
        private BigDecimal totalCollectedAmount;
        private BigDecimal settledAmount;
        private String settlementMethod;
        private String settlementReferenceExternal;
        private LocalDate settlementDate;
        private CodSettlementStatus status;
        private String verifiedByName;
        private Instant verifiedAt;
        private String notes;
        private Instant createdAt;
    }

    @Data
    @Builder
    public static class DeliveryDashboardReportDto {
        private long unassignedDeliveries;
        private long activeDeliveries;
        private long completedDeliveries;
        private long failedDeliveries;
        private long availablePartners;
        private BigDecimal todaysCodCollected;
        private BigDecimal outstandingCodSettlements;
        private BigDecimal averageDeliveryMinutes;
        private BigDecimal onTimeDeliveryPercentage;
    }
}
