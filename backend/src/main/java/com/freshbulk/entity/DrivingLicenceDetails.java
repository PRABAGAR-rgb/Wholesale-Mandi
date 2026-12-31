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
        name = "driving_licence_details",
        uniqueConstraints = @UniqueConstraint(name = "uk_dl_partner", columnNames = "delivery_partner_id")
)
public class DrivingLicenceDetails extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "delivery_partner_id", nullable = false, foreignKey = @ForeignKey(name = "fk_dl_partner"))
    private DeliveryPartnerProfile deliveryPartner;

    @NotBlank
    @Size(max = 150)
    @Column(name = "holder_name", nullable = false, length = 150)
    private String holderName;

    @NotBlank
    @Column(name = "encrypted_licence_number", nullable = false, columnDefinition = "TEXT")
    private String encryptedLicenceNumber;

    @NotBlank
    @Size(max = 64)
    @Column(name = "masked_licence_number", nullable = false, length = 64)
    private String maskedLicenceNumber;

    @NotBlank
    @Size(max = 120)
    @Column(name = "issuing_authority", nullable = false, length = 120)
    private String issuingAuthority;

    @NotBlank
    @Size(max = 80)
    @Column(name = "issuing_state", nullable = false, length = 80)
    private String issuingState;

    @NotNull
    @Column(name = "issue_date", nullable = false)
    private LocalDate issueDate;

    @NotNull
    @Column(name = "expiry_date", nullable = false)
    private LocalDate expiryDate;

    @NotBlank
    @Size(max = 150)
    @Column(name = "authorized_vehicle_classes", nullable = false, length = 150)
    private String authorizedVehicleClasses;
}
