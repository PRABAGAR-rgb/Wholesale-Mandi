package com.freshbulk.entity;

import com.freshbulk.enums.AvailabilityStatus;
import com.freshbulk.enums.VerificationStatus;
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
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(
        name = "delivery_partner_profiles",
        uniqueConstraints = @UniqueConstraint(name = "uk_delivery_partner_profiles_user_id", columnNames = "user_id")
)
public class DeliveryPartnerProfile extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, foreignKey = @ForeignKey(name = "fk_delivery_partner_profiles_user"))
    private User user;

    @NotBlank
    @Size(max = 60)
    @Column(name = "vehicle_type", nullable = false, length = 60)
    private String vehicleType;

    @NotBlank
    @Size(max = 30)
    @Column(name = "vehicle_number", nullable = false, length = 30)
    private String vehicleNumber;

    @Size(max = 150)
    @Column(name = "vehicle_owner_name", length = 150)
    private String vehicleOwnerName;

    @Size(max = 100)
    @Column(name = "vehicle_manufacturer", length = 100)
    private String vehicleManufacturer;

    @Size(max = 100)
    @Column(name = "vehicle_model", length = 100)
    private String vehicleModel;

    @Column(name = "vehicle_registration_date")
    private LocalDate vehicleRegistrationDate;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "availability_status", nullable = false, length = 30)
    private AvailabilityStatus availabilityStatus = AvailabilityStatus.OFFLINE;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "verification_status", nullable = false, length = 30)
    private VerificationStatus verificationStatus = VerificationStatus.PENDING;

    @Size(max = 500)
    @Column(name = "rejection_reason", length = 500)
    private String rejectionReason;

    @Size(max = 150)
    @Column(name = "service_area", length = 150)
    private String serviceArea;

    @NotNull
    @Column(name = "max_capacity_kg", nullable = false, precision = 12, scale = 3)
    private BigDecimal maxCapacityKg = new BigDecimal("500.000");

    @Column(name = "is_active", nullable = false)
    private boolean active = true;
}
