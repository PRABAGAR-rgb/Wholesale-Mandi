package com.freshbulk.entity;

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
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(
        name = "supplier_profiles",
        uniqueConstraints = @UniqueConstraint(name = "uk_supplier_profiles_user_id", columnNames = "user_id")
)
public class SupplierProfile extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, foreignKey = @ForeignKey(name = "fk_supplier_profiles_user"))
    private User user;

    @NotBlank
    @Size(max = 200)
    @Column(name = "supplier_name", nullable = false, length = 200)
    private String supplierName;

    @Size(max = 200)
    @Column(name = "farm_name", length = 200)
    private String farmName;

    @Size(max = 100)
    @Column(name = "business_registration_number", length = 100)
    private String businessRegistrationNumber;

    @Size(max = 20)
    @Column(name = "gst_number", length = 20)
    private String gstNumber;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "verification_status", nullable = false, length = 30)
    private VerificationStatus verificationStatus = VerificationStatus.PENDING;

    @NotNull
    @DecimalMin(value = "0.00")
    @DecimalMax(value = "5.00")
    @Column(name = "rating", nullable = false, precision = 3, scale = 2)
    private BigDecimal rating = new BigDecimal("0.00");

    @Size(max = 500)
    @Column(name = "rejection_reason", length = 500)
    private String rejectionReason;

    @Size(max = 60)
    @Column(name = "supplier_category", length = 60)
    private String supplierCategory;

    @Size(max = 1000)
    @Column(name = "internal_notes", length = 1000)
    private String internalNotes;
}
