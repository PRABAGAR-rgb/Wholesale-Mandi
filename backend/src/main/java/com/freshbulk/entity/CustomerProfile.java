package com.freshbulk.entity;

import com.freshbulk.enums.BusinessType;
import com.freshbulk.enums.CreditStatus;
import com.freshbulk.enums.CustomerSegment;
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
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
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
        name = "customer_profiles",
        uniqueConstraints = @UniqueConstraint(name = "uk_customer_profiles_user_id", columnNames = "user_id")
)
public class CustomerProfile extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, foreignKey = @ForeignKey(name = "fk_customer_profiles_user"))
    private User user;

    @NotBlank
    @Size(max = 200)
    @Column(name = "business_name", nullable = false, length = 200)
    private String businessName;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "business_type", nullable = false, length = 40)
    private BusinessType businessType;

    @Size(max = 20)
    @Column(name = "gst_number", length = 20)
    private String gstNumber;

    @NotBlank
    @Size(max = 150)
    @Column(name = "contact_person", nullable = false, length = 150)
    private String contactPerson;

    @NotBlank
    @Pattern(regexp = "^\\+?[1-9]\\d{6,14}$")
    @Size(max = 20)
    @Column(name = "business_phone", nullable = false, length = 20)
    private String businessPhone;

    @NotNull
    @DecimalMin(value = "0.00")
    @Column(name = "credit_limit", nullable = false, precision = 15, scale = 2)
    private BigDecimal creditLimit = BigDecimal.ZERO.setScale(2);

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "verification_status", nullable = false, length = 30)
    private VerificationStatus verificationStatus = VerificationStatus.PENDING;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "customer_segment", nullable = false, length = 30)
    private CustomerSegment customerSegment = CustomerSegment.NEW;

    @Column(name = "credit_period_days", nullable = false)
    private int creditPeriodDays = 0;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "credit_status", nullable = false, length = 30)
    private CreditStatus creditStatus = CreditStatus.NOT_APPROVED;

    @Column(name = "credit_approved_at")
    private Instant creditApprovedAt;

    @Column(name = "credit_approved_by")
    private Long creditApprovedBy;

    @Size(max = 500)
    @Column(name = "credit_notes", length = 500)
    private String creditNotes;
}
