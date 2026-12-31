package com.freshbulk.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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

import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(
        name = "vehicle_insurance_details",
        uniqueConstraints = @UniqueConstraint(name = "uk_vi_partner", columnNames = "delivery_partner_id")
)
public class VehicleInsuranceDetails extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "delivery_partner_id", nullable = false, foreignKey = @ForeignKey(name = "fk_vi_partner"))
    private DeliveryPartnerProfile deliveryPartner;

    @NotBlank
    @Size(max = 150)
    @Column(name = "insurance_provider", nullable = false, length = 150)
    private String insuranceProvider;

    @NotBlank
    @Column(name = "encrypted_policy_number", nullable = false, columnDefinition = "TEXT")
    private String encryptedPolicyNumber;

    @NotBlank
    @Size(max = 64)
    @Column(name = "masked_policy_number", nullable = false, length = 64)
    private String maskedPolicyNumber;

    @NotNull
    @Column(name = "policy_start_date", nullable = false)
    private LocalDate policyStartDate;

    @NotNull
    @Column(name = "policy_expiry_date", nullable = false)
    private LocalDate policyExpiryDate;
}
