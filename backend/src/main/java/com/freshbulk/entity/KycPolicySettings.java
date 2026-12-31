package com.freshbulk.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.validation.constraints.Min;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "kyc_policy_settings")
public class KycPolicySettings extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "require_aadhaar_or_alt_id", nullable = false)
    private boolean requireAadhaarOrAltId = true;

    @Column(name = "require_pan", nullable = false)
    private boolean requirePan = false;

    @Column(name = "require_driving_licence", nullable = false)
    private boolean requireDrivingLicence = true;

    @Column(name = "require_vehicle_rc", nullable = false)
    private boolean requireVehicleRc = true;

    @Column(name = "require_vehicle_insurance", nullable = false)
    private boolean requireVehicleInsurance = true;

    @Column(name = "require_kyc_for_new_partner_assignment", nullable = false)
    private boolean requireKycForNewPartnerAssignment = true;

    @Min(0)
    @Column(name = "existing_partner_grace_period_days", nullable = false)
    private int existingPartnerGracePeriodDays = 30;

    @Min(1)
    @Column(name = "retention_days_after_superseded", nullable = false)
    private int retentionDaysAfterSuperseded = 90;

    @Min(1)
    @Column(name = "retention_days_after_rejection", nullable = false)
    private int retentionDaysAfterRejection = 180;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "updated_by", foreignKey = @ForeignKey(name = "fk_kyc_policy_updater"))
    private User updatedBy;
}
