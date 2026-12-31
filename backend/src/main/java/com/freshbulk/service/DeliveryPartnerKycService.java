package com.freshbulk.service;

import com.freshbulk.config.KycProperties;
import com.freshbulk.dto.kyc.KycDtos;
import com.freshbulk.entity.DeliveryPartnerDocument;
import com.freshbulk.entity.DeliveryPartnerKyc;
import com.freshbulk.entity.DeliveryPartnerProfile;
import com.freshbulk.entity.DocumentVerificationHistory;
import com.freshbulk.entity.KycPolicySettings;
import com.freshbulk.enums.DocumentSide;
import com.freshbulk.enums.DocumentVerificationStatus;
import com.freshbulk.enums.KycDocumentType;
import com.freshbulk.enums.KycStatus;
import com.freshbulk.enums.VerificationStatus;
import com.freshbulk.exception.BadRequestException;
import com.freshbulk.exception.ResourceNotFoundException;
import com.freshbulk.repository.DeliveryPartnerDocumentRepository;
import com.freshbulk.repository.DeliveryPartnerKycRepository;
import com.freshbulk.repository.DeliveryPartnerProfileRepository;
import com.freshbulk.repository.DocumentVerificationHistoryRepository;
import com.freshbulk.repository.KycPolicySettingsRepository;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Coordinates delivery partner KYC lifecycle, progress calculation,
 * submission workflow, and configurable delivery assignment eligibility checks.
 */
@Service
@RequiredArgsConstructor
public class DeliveryPartnerKycService {

    private static final Set<KycDocumentType> PROFILE_KYC_DOC_TYPES = EnumSet.of(
            KycDocumentType.AADHAAR_CARD,
            KycDocumentType.ALT_GOVERNMENT_ID,
            KycDocumentType.PAN_CARD,
            KycDocumentType.DRIVING_LICENCE
    );

    private final DeliveryPartnerProfileRepository partnerRepository;
    private final DeliveryPartnerKycRepository kycRepository;
    private final DeliveryPartnerDocumentRepository documentRepository;
    private final DocumentVerificationHistoryRepository historyRepository;
    private final KycPolicySettingsRepository policyRepository;
    private final DrivingLicenceService drivingLicenceService;
    private final VehicleDocumentService vehicleDocumentService;
    private final KycNotificationService kycNotificationService;
    private final DocumentAccessAuditService auditService;
    private final KycProperties kycProperties;

    @Transactional
    public KycPolicySettings getOrInitializePolicy() {
        return policyRepository.findTopByOrderByIdAsc().orElseGet(() -> {
            KycPolicySettings settings = new KycPolicySettings();
            settings.setRequireAadhaarOrAltId(true);
            settings.setRequirePan(false);
            settings.setRequireDrivingLicence(true);
            settings.setRequireVehicleRc(true);
            settings.setRequireVehicleInsurance(true);
            settings.setRequireKycForNewPartnerAssignment(kycProperties.isRequireKycForNewPartnerAssignment());
            settings.setExistingPartnerGracePeriodDays(kycProperties.getExistingPartnerGracePeriodDays());
            settings.setRetentionDaysAfterSuperseded(kycProperties.getRetentionDaysAfterSuperseded());
            settings.setRetentionDaysAfterRejection(kycProperties.getRetentionDaysAfterRejection());
            return policyRepository.save(settings);
        });
    }

    @Transactional
    public DeliveryPartnerKyc ensureKycRecord(DeliveryPartnerProfile partner, KycPolicySettings policy) {
        return kycRepository.findByDeliveryPartnerId(partner.getId()).orElseGet(() -> {
            DeliveryPartnerKyc kyc = new DeliveryPartnerKyc();
            kyc.setDeliveryPartner(partner);
            kyc.setOverallStatus(KycStatus.NOT_STARTED);
            if (partner.getVerificationStatus() == VerificationStatus.APPROVED
                    && policy.getExistingPartnerGracePeriodDays() > 0) {
                kyc.setGracePeriodEndsAt(Instant.now().plus(policy.getExistingPartnerGracePeriodDays(), ChronoUnit.DAYS));
            }
            return kycRepository.save(kyc);
        });
    }

    @Transactional
    public DeliveryPartnerKyc recalculateOverallStatus(Long deliveryPartnerId) {
        DeliveryPartnerProfile partner = partnerRepository.findById(deliveryPartnerId)
                .orElseThrow(() -> new ResourceNotFoundException("Delivery partner profile not found."));
        KycPolicySettings policy = getOrInitializePolicy();
        DeliveryPartnerKyc kyc = ensureKycRecord(partner, policy);
        List<DeliveryPartnerDocument> activeDocs = documentRepository
                .findByDeliveryPartnerIdAndActiveVersionTrueOrderByDocumentTypeAscDocumentSideAsc(deliveryPartnerId);

        KycProgressCalculation calc = calculateProgressAndStatus(activeDocs, policy);
        kyc.setOverallStatus(calc.overallStatus());
        kyc.setLastCalculatedAt(Instant.now());
        if (calc.overallStatus() == KycStatus.VERIFIED && kyc.getVerifiedAt() == null) {
            kyc.setVerifiedAt(Instant.now());
        } else if (calc.overallStatus() != KycStatus.VERIFIED) {
            kyc.setVerifiedAt(null);
            kyc.setVerifiedBy(null);
        }
        return kycRepository.save(kyc);
    }

    @Transactional
    public KycDtos.DeliveryPartnerKycSummaryDto getKycSummaryForUser(Long userId) {
        DeliveryPartnerProfile partner = partnerRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Delivery partner profile not found."));
        return buildSummary(partner);
    }

    @Transactional
    public KycDtos.DeliveryPartnerKycSummaryDto getKycSummaryForPartnerId(Long deliveryPartnerId) {
        DeliveryPartnerProfile partner = partnerRepository.findById(deliveryPartnerId)
                .orElseThrow(() -> new ResourceNotFoundException("Delivery partner profile not found."));
        return buildSummary(partner);
    }

    @Transactional
    public KycDtos.DeliveryPartnerKycSummaryDto submitForVerification(Long userId, HttpServletRequest request) {
        DeliveryPartnerProfile partner = partnerRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Delivery partner profile not found."));
        KycPolicySettings policy = getOrInitializePolicy();
        List<DeliveryPartnerDocument> activeDocs = documentRepository
                .findByDeliveryPartnerIdAndActiveVersionTrueOrderByDocumentTypeAscDocumentSideAsc(partner.getId());

        if (activeDocs.isEmpty()) {
            throw new BadRequestException("Upload at least one KYC document before submitting for verification.");
        }

        Instant now = Instant.now();
        int transitionedCount = 0;
        for (DeliveryPartnerDocument doc : activeDocs) {
            if (doc.getVerificationStatus() == DocumentVerificationStatus.DRAFT
                    || doc.getVerificationStatus() == DocumentVerificationStatus.NOT_SUBMITTED) {
                DocumentVerificationStatus prev = doc.getVerificationStatus();
                doc.setVerificationStatus(DocumentVerificationStatus.PENDING_VERIFICATION);
                doc.setSubmittedAt(now);
                doc = documentRepository.save(doc);

                DocumentVerificationHistory hist = new DocumentVerificationHistory();
                hist.setDocument(doc);
                hist.setDeliveryPartner(partner);
                hist.setActionType("SUBMITTED_FOR_VERIFICATION");
                hist.setPreviousStatus(prev);
                hist.setNewStatus(DocumentVerificationStatus.PENDING_VERIFICATION);
                hist.setReviewer(partner.getUser());
                hist.setReviewerNameSnapshot(partner.getUser().getFullName());
                hist.setReviewNotes("Submitted by delivery partner");
                historyRepository.save(hist);
                transitionedCount++;
            }
        }

        if (transitionedCount == 0
                && activeDocs.stream().noneMatch(d -> d.getVerificationStatus() == DocumentVerificationStatus.PENDING_VERIFICATION)) {
            throw new BadRequestException("No draft KYC documents require submission.");
        }

        DeliveryPartnerKyc kyc = recalculateOverallStatus(partner.getId());
        if (kyc.getSubmittedAt() == null) {
            kyc.setSubmittedAt(now);
            kycRepository.save(kyc);
        }

        kycNotificationService.notifyKycSubmitted(partner);
        auditService.logAction(
                userId,
                "DELIVERY_PARTNER",
                "KYC_SUBMITTED",
                "DELIVERY_PARTNER_KYC",
                kyc.getId(),
                "SUCCESS",
                Map.of("partnerId", partner.getId(), "submittedDocuments", transitionedCount),
                request
        );

        return buildSummary(partner);
    }

    /**
     * Evaluates configurable assignment eligibility preserving existing approved partners
     * within grace period while blocking expired legally/operationally required driving docs.
     */
    @Transactional(readOnly = true)
    public EligibilityResult evaluateDeliveryAssignmentEligibility(DeliveryPartnerProfile partner) {
        KycPolicySettings policy = getOrInitializePolicy();
        DeliveryPartnerKyc kyc = kycRepository.findByDeliveryPartnerId(partner.getId()).orElse(null);
        List<DeliveryPartnerDocument> activeDocs = documentRepository
                .findByDeliveryPartnerIdAndActiveVersionTrueOrderByDocumentTypeAscDocumentSideAsc(partner.getId());

        // Prevent new assignments when required driving licence or recorded insurance compliance has expired
        LocalDate today = LocalDate.now(ZoneId.of(kycProperties.getBusinessTimezone()));
        for (DeliveryPartnerDocument doc : activeDocs) {
            boolean drivingOrInsurance = doc.getDocumentType() == KycDocumentType.DRIVING_LICENCE
                    || doc.getDocumentType() == KycDocumentType.VEHICLE_INSURANCE;
            boolean requiredForAssignment = (doc.getDocumentType() == KycDocumentType.DRIVING_LICENCE && policy.isRequireDrivingLicence())
                    || (doc.getDocumentType() == KycDocumentType.VEHICLE_INSURANCE && policy.isRequireVehicleInsurance());
            if (drivingOrInsurance && requiredForAssignment
                    && (doc.getVerificationStatus() == DocumentVerificationStatus.EXPIRED
                    || (doc.getExpiryDate() != null && doc.getExpiryDate().isBefore(today)))) {
                return new EligibilityResult(
                        false,
                        "Required " + doc.getDocumentType().name().replace('_', ' ') + " has expired. Partner must renew it in My Profile before receiving new deliveries."
                );
            }
        }
        KycDtos.VehicleInsuranceDto insuranceMeta = vehicleDocumentService.getInsuranceForPartner(partner.getId());
        if (policy.isRequireVehicleInsurance() && insuranceMeta != null && "EXPIRED".equals(insuranceMeta.getCoverageStatus())) {
            return new EligibilityResult(
                    false,
                    "Recorded vehicle insurance policy has expired. Update compliance in administrative fleet verification before dispatch."
            );
        }

        KycProgressCalculation calc = calculateProgressAndStatus(activeDocs, policy);
        if (calc.overallStatus() == KycStatus.VERIFIED) {
            return new EligibilityResult(true, "All required KYC documents are verified and active.");
        }

        // Preserve existing approved partners cleanly during configured grace window
        if (partner.getVerificationStatus() == VerificationStatus.APPROVED) {
            Instant graceEnd = kyc != null ? kyc.getGracePeriodEndsAt() : null;
            if (graceEnd == null && policy.getExistingPartnerGracePeriodDays() > 0) {
                return new EligibilityResult(
                        true,
                        "Existing approved partner is within KYC migration grace period (" + policy.getExistingPartnerGracePeriodDays() + " days remaining). Please complete KYC in My Profile."
                );
            }
            if (graceEnd != null && graceEnd.isAfter(Instant.now())) {
                return new EligibilityResult(
                        true,
                        "Existing approved partner is within KYC grace period until " + graceEnd.toString() + "."
                );
            }
            if (policy.getExistingPartnerGracePeriodDays() > 0 && policy.isRequireKycForNewPartnerAssignment()) {
                return new EligibilityResult(
                        false,
                        "KYC migration grace period has ended and required KYC documents are incomplete or unverified."
                );
            }
        }

        if (policy.isRequireKycForNewPartnerAssignment()) {
            return new EligibilityResult(
                    false,
                    "Required KYC documents must be verified before assigning new deliveries."
            );
        }
        return new EligibilityResult(true, "KYC verification optional under current dispatch policy.");
    }

    @Transactional(readOnly = true)
    public void enforceAssignmentEligibility(DeliveryPartnerProfile partner) {
        EligibilityResult eligibility = evaluateDeliveryAssignmentEligibility(partner);
        if (!eligibility.eligible()) {
            throw new BadRequestException(eligibility.note());
        }
    }

    @Transactional(readOnly = true)
    public List<KycDtos.KycHistoryItemDto> getHistoryForPartner(Long deliveryPartnerId) {
        return historyRepository.findByDeliveryPartnerIdOrderByCreatedAtDesc(deliveryPartnerId).stream()
                .map(this::toHistoryDto)
                .toList();
    }

    public KycDtos.DeliveryPartnerKycSummaryDto buildSummary(DeliveryPartnerProfile partner) {
        KycPolicySettings policy = getOrInitializePolicy();
        DeliveryPartnerKyc kyc = ensureKycRecord(partner, policy);
        List<DeliveryPartnerDocument> activeDocs = documentRepository
                .findByDeliveryPartnerIdAndActiveVersionTrueOrderByDocumentTypeAscDocumentSideAsc(partner.getId());
        KycProgressCalculation calc = calculateProgressAndStatus(activeDocs, policy);
        EligibilityResult eligibility = evaluateDeliveryAssignmentEligibility(partner);

        return KycDtos.DeliveryPartnerKycSummaryDto.builder()
                .deliveryPartnerId(partner.getId())
                .userId(partner.getUser().getId())
                .fullName(partner.getUser().getFullName())
                .email(partner.getUser().getEmail())
                .phoneNumber(partner.getUser().getPhoneNumber())
                .profileImageUrl(partner.getUser().getProfileImageUrl())
                .accountStatus(partner.getUser().getAccountStatus())
                .emailVerified(partner.getUser().isEmailVerified())
                .overallStatus(calc.overallStatus())
                .submittedAt(kyc.getSubmittedAt())
                .verifiedAt(kyc.getVerifiedAt())
                .verifiedByName(kyc.getVerifiedBy() != null ? kyc.getVerifiedBy().getFullName() : null)
                .rejectionReason(kyc.getRejectionReason())
                .gracePeriodEndsAt(kyc.getGracePeriodEndsAt())
                .eligibleForNewAssignments(eligibility.eligible())
                .assignmentEligibilityNote(eligibility.note())
                .privacyNotice(kycProperties.getPrivacyNotice())
                .verificationDisclaimer("FreshBulk internal document review verifies document legibility and uploaded metadata only. It does not claim official UIDAI Aadhaar authentication, Income Tax NSDL PAN verification, or Parivahan/RTO government portal validation.")
                .progress(calc.progress())
                .policy(toPolicyDto(policy))
                .vehicleProfile(vehicleDocumentService.toVehicleProfileDto(partner))
                .drivingLicence(drivingLicenceService.getForPartner(partner.getId()))
                .vehicleInsurance(vehicleDocumentService.getInsuranceForPartner(partner.getId()))
                .documents(activeDocs.stream().map(this::toDocumentDto).toList())
                .history(getHistoryForPartner(partner.getId()))
                .build();
    }

    public KycProgressCalculation calculateProgressAndStatus(
            List<DeliveryPartnerDocument> activeDocs,
            KycPolicySettings policy
    ) {
        List<KycDocumentType> required = new ArrayList<>();
        if (policy.isRequireAadhaarOrAltId()) {
            required.add(KycDocumentType.AADHAAR_CARD);
        }
        if (policy.isRequirePan()) {
            required.add(KycDocumentType.PAN_CARD);
        }
        if (policy.isRequireDrivingLicence()) {
            required.add(KycDocumentType.DRIVING_LICENCE);
        }
        // Vehicle RC, Insurance & compliance docs remain tracked separately for administrative review
        List<DeliveryPartnerDocument> kycProfileDocs = activeDocs.stream()
                .filter(d -> PROFILE_KYC_DOC_TYPES.contains(d.getDocumentType()))
                .toList();

        int submitted = 0;
        int approved = 0;
        int pending = 0;
        int rejected = 0;
        int replacementReq = 0;
        int expired = 0;
        List<KycDocumentType> missing = new ArrayList<>();

        LocalDate today = LocalDate.now(ZoneId.of(kycProperties.getBusinessTimezone()));

        for (KycDocumentType reqType : required) {
            List<DeliveryPartnerDocument> matching = filterRequiredSlotDocs(kycProfileDocs, reqType);
            if (matching.isEmpty()) {
                missing.add(reqType);
                continue;
            }
            // Primary front/single doc drives requirement satisfaction
            DeliveryPartnerDocument primary = matching.stream()
                    .filter(d -> d.getDocumentSide() == DocumentSide.FRONT || d.getDocumentSide() == DocumentSide.SINGLE)
                    .findFirst()
                    .orElse(matching.get(0));

            DocumentVerificationStatus effStatus = effectiveStatus(primary, today);
            if (effStatus != DocumentVerificationStatus.NOT_SUBMITTED && effStatus != DocumentVerificationStatus.DRAFT) {
                submitted++;
            }
            if (effStatus == DocumentVerificationStatus.APPROVED) {
                // Ensure if back side exists and was explicitly rejected/replacement_required, category is not yet approved
                boolean backBlocked = matching.stream().anyMatch(d -> {
                    DocumentVerificationStatus s = effectiveStatus(d, today);
                    return s == DocumentVerificationStatus.REJECTED || s == DocumentVerificationStatus.REPLACEMENT_REQUIRED || s == DocumentVerificationStatus.EXPIRED;
                });
                if (!backBlocked) {
                    approved++;
                }
            }
        }

        boolean anyExpired = false;
        boolean anyReplacement = false;
        boolean anyRejected = false;
        boolean anyUnderReview = false;
        boolean anyPending = false;

        for (DeliveryPartnerDocument doc : kycProfileDocs) {
            DocumentVerificationStatus s = effectiveStatus(doc, today);
            if (s == DocumentVerificationStatus.EXPIRED) {
                expired++;
                anyExpired = true;
            } else if (s == DocumentVerificationStatus.REPLACEMENT_REQUIRED) {
                replacementReq++;
                anyReplacement = true;
            } else if (s == DocumentVerificationStatus.REJECTED) {
                rejected++;
                anyRejected = true;
            } else if (s == DocumentVerificationStatus.UNDER_REVIEW) {
                pending++;
                anyUnderReview = true;
            } else if (s == DocumentVerificationStatus.PENDING_VERIFICATION) {
                pending++;
                anyPending = true;
            }
        }

        KycStatus overall;
        if (kycProfileDocs.isEmpty()) {
            overall = KycStatus.NOT_STARTED;
        } else if (anyExpired) {
            overall = KycStatus.EXPIRED;
        } else if (anyReplacement) {
            overall = KycStatus.ACTION_REQUIRED;
        } else if (anyRejected) {
            overall = KycStatus.REJECTED;
        } else if (!required.isEmpty() && approved == required.size() && !anyUnderReview && !anyPending
                && kycProfileDocs.stream().noneMatch(d -> effectiveStatus(d, today) == DocumentVerificationStatus.DRAFT)) {
            overall = KycStatus.VERIFIED;
        } else if (anyUnderReview) {
            overall = KycStatus.UNDER_REVIEW;
        } else if (anyPending) {
            overall = KycStatus.PENDING_VERIFICATION;
        } else {
            overall = KycStatus.INCOMPLETE;
        }

        int totalRequired = required.size();
        int pct = totalRequired == 0 ? 100 : Math.min(100, (int) Math.round((approved * 100.0) / totalRequired));

        KycDtos.KycProgressDto progress = KycDtos.KycProgressDto.builder()
                .requiredCount(totalRequired)
                .submittedCount(submitted)
                .approvedCount(approved)
                .pendingCount(pending)
                .rejectedCount(rejected)
                .replacementRequiredCount(replacementReq)
                .expiredCount(expired)
                .completionPercent(pct)
                .requiredDocumentTypes(required)
                .missingRequiredDocumentTypes(missing)
                .build();

        return new KycProgressCalculation(overall, progress);
    }

    private List<DeliveryPartnerDocument> filterRequiredSlotDocs(List<DeliveryPartnerDocument> activeDocs, KycDocumentType reqType) {
        if (reqType == KycDocumentType.AADHAAR_CARD) {
            Set<KycDocumentType> accepted = EnumSet.of(KycDocumentType.AADHAAR_CARD, KycDocumentType.ALT_GOVERNMENT_ID);
            List<DeliveryPartnerDocument> aadhaar = activeDocs.stream()
                    .filter(d -> d.getDocumentType() == KycDocumentType.AADHAAR_CARD)
                    .toList();
            if (!aadhaar.isEmpty()) {
                return aadhaar;
            }
            return activeDocs.stream().filter(d -> accepted.contains(d.getDocumentType())).toList();
        }
        return activeDocs.stream().filter(d -> d.getDocumentType() == reqType).toList();
    }

    private DocumentVerificationStatus effectiveStatus(DeliveryPartnerDocument doc, LocalDate today) {
        if (doc.getExpiryDate() != null && doc.getExpiryDate().isBefore(today)
                && doc.getVerificationStatus() == DocumentVerificationStatus.APPROVED) {
            return DocumentVerificationStatus.EXPIRED;
        }
        return doc.getVerificationStatus();
    }

    public KycDtos.KycDocumentDto toDocumentDto(DeliveryPartnerDocument doc) {
        DrivingLicenceService.ExpiryEvaluation eval = drivingLicenceService.evaluateExpiry(doc.getExpiryDate());
        return KycDtos.KycDocumentDto.builder()
                .id(doc.getId())
                .documentType(doc.getDocumentType())
                .documentSide(doc.getDocumentSide())
                .maskedDocumentNumber(doc.getMaskedDocumentNumber())
                .documentHolderName(doc.getDocumentHolderName())
                .originalFilenameSanitized(doc.getOriginalFilenameSanitized())
                .contentType(doc.getContentType())
                .fileSize(doc.getFileSize())
                .issueDate(doc.getIssueDate())
                .expiryDate(doc.getExpiryDate())
                .verificationStatus(doc.getVerificationStatus())
                .rejectionReason(doc.getRejectionReason())
                .reviewerNotes(doc.getReviewerNotes())
                .reviewedByName(doc.getReviewedBy() != null ? doc.getReviewedBy().getFullName() : null)
                .reviewedAt(doc.getReviewedAt())
                .submittedAt(doc.getSubmittedAt())
                .updatedAt(doc.getUpdatedAt())
                .expiryWarningLevel(eval.level())
                .daysUntilExpiry(eval.daysRemaining())
                .build();
    }

    public KycDtos.KycHistoryItemDto toHistoryDto(DocumentVerificationHistory h) {
        return KycDtos.KycHistoryItemDto.builder()
                .id(h.getId())
                .documentId(h.getDocument() != null ? h.getDocument().getId() : null)
                .documentType(h.getDocument() != null ? h.getDocument().getDocumentType() : null)
                .documentSide(h.getDocument() != null ? h.getDocument().getDocumentSide() : null)
                .actionType(h.getActionType())
                .previousStatus(h.getPreviousStatus())
                .newStatus(h.getNewStatus())
                .reviewerName(h.getReviewerNameSnapshot() != null
                        ? h.getReviewerNameSnapshot()
                        : (h.getReviewer() != null ? h.getReviewer().getFullName() : null))
                .reviewReason(h.getReviewReason())
                .reviewNotes(h.getReviewNotes())
                .createdAt(h.getCreatedAt())
                .build();
    }

    public KycDtos.KycPolicyDto toPolicyDto(KycPolicySettings settings) {
        return KycDtos.KycPolicyDto.builder()
                .requireAadhaarOrAltId(settings.isRequireAadhaarOrAltId())
                .requirePan(settings.isRequirePan())
                .requireDrivingLicence(settings.isRequireDrivingLicence())
                .requireVehicleRc(settings.isRequireVehicleRc())
                .requireVehicleInsurance(settings.isRequireVehicleInsurance())
                .requireKycForNewPartnerAssignment(settings.isRequireKycForNewPartnerAssignment())
                .existingPartnerGracePeriodDays(settings.getExistingPartnerGracePeriodDays())
                .retentionDaysAfterSuperseded(settings.getRetentionDaysAfterSuperseded())
                .retentionDaysAfterRejection(settings.getRetentionDaysAfterRejection())
                .updatedAt(settings.getUpdatedAt())
                .build();
    }

    public record KycProgressCalculation(KycStatus overallStatus, KycDtos.KycProgressDto progress) {
    }

    public record EligibilityResult(boolean eligible, String note) {
    }
}
