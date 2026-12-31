package com.freshbulk.entity;

import com.freshbulk.enums.DeliveryFailureCategory;
import com.freshbulk.enums.DeliveryStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(
        name = "deliveries",
        uniqueConstraints = @UniqueConstraint(name = "uk_deliveries_tracking_number", columnNames = "tracking_number")
)
public class Delivery extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false, foreignKey = @ForeignKey(name = "fk_deliveries_order"))
    private Order order;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "delivery_partner_id", foreignKey = @ForeignKey(name = "fk_deliveries_partner"))
    private DeliveryPartnerProfile deliveryPartner;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "delivery_zone_id", foreignKey = @ForeignKey(name = "fk_deliveries_zone"))
    private DeliveryZone deliveryZone;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "delivery_slot_id", foreignKey = @ForeignKey(name = "fk_deliveries_slot"))
    private DeliverySlot deliverySlot;

    @Column(name = "delivery_address_snapshot", columnDefinition = "TEXT")
    private String deliveryAddressSnapshot;

    @NotBlank
    @Size(max = 80)
    @Column(name = "tracking_number", nullable = false, length = 80)
    private String trackingNumber;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "delivery_status", nullable = false, length = 30)
    private DeliveryStatus deliveryStatus = DeliveryStatus.PENDING_ASSIGNMENT;

    @Column(name = "scheduled_at")
    private Instant scheduledAt;

    @Column(name = "estimated_delivery_time")
    private Instant estimatedDeliveryTime;

    @Column(name = "assigned_at")
    private Instant assignedAt;

    @Column(name = "accepted_at")
    private Instant acceptedAt;

    @Column(name = "picked_up_at")
    private Instant pickedUpAt;

    @Column(name = "out_for_delivery_at")
    private Instant outForDeliveryAt;

    @Column(name = "arrived_at")
    private Instant arrivedAt;

    @Column(name = "delivered_at")
    private Instant deliveredAt;

    @Size(max = 500)
    @Column(name = "failed_reason", length = 500)
    private String failedReason;

    @Enumerated(EnumType.STRING)
    @Column(name = "failure_category", length = 40)
    private DeliveryFailureCategory failureCategory;

    @Column(name = "delivery_attempts", nullable = false)
    private int deliveryAttempts = 0;

    @NotNull
    @Column(name = "total_package_weight_kg", nullable = false, precision = 15, scale = 3)
    private BigDecimal totalPackageWeightKg = new BigDecimal("0.000");

    @NotNull
    @Column(name = "delivery_charge", nullable = false, precision = 15, scale = 2)
    private BigDecimal deliveryCharge = new BigDecimal("0.00");

    @NotNull
    @Column(name = "cod_expected_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal codExpectedAmount = new BigDecimal("0.00");

    @NotNull
    @Column(name = "cod_collected_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal codCollectedAmount = new BigDecimal("0.00");

    @Column(name = "cod_collected_at")
    private Instant codCollectedAt;

    @Size(max = 500)
    @Column(name = "delivery_notes", length = 500)
    private String deliveryNotes;

    @Size(max = 500)
    @Column(name = "proof_of_delivery_url", length = 500)
    private String proofOfDeliveryUrl;

    @Size(max = 120)
    @Column(name = "proof_reference", length = 120)
    private String proofReference;

    @Size(max = 150)
    @Column(name = "recipient_name", length = 150)
    private String recipientName;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "admin_override_by", foreignKey = @ForeignKey(name = "fk_deliveries_override_by"))
    private User adminOverrideBy;

    @Size(max = 500)
    @Column(name = "admin_override_reason", length = 500)
    private String adminOverrideReason;

    @Version
    @Column(name = "version", nullable = false)
    private Long version = 0L;
}
