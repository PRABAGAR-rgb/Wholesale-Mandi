package com.freshbulk.service;

import com.freshbulk.config.KycProperties;
import com.freshbulk.dto.admin.SecurityAuditLogDto;
import com.freshbulk.dto.common.PagedResponse;
import com.freshbulk.dto.kyc.KycDtos;
import com.freshbulk.entity.DeliveryPartnerDocument;
import com.freshbulk.entity.DeliveryPartnerKyc;
import com.freshbulk.entity.DeliveryPartnerProfile;
import com.freshbulk.entity.DocumentVerificationHistory;
import com.freshbulk.entity.ErpAuditLog;
import com.freshbulk.entity.KycPolicySettings;
import com.freshbulk.entity.User;
import com.freshbulk.enums.DocumentVerificationStatus;
import com.freshbulk.enums.KycStatus;
import com.freshbulk.exception.BadRequestException;
import com.freshbulk.exception.ForbiddenActionException;
import com.freshbulk.exception.ResourceNotFoundException;
import com.freshbulk.repository.DeliveryPartnerDocumentRepository;
import com.freshbulk.repository.DeliveryPartnerKycRepository;
import com.freshbulk.repository.DeliveryPartnerProfileRepository;
import com.freshbulk.repository.DocumentVerificationHistoryRepository;
import com.freshbulk.repository.ErpAuditLogRepository;
import com.freshbulk.repository.KycPolicySettingsRepository;
import com.freshbulk.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class DocumentVerificationService {

    private final DeliveryPartnerProfileRepository partnerRepository;
    private final DeliveryPartnerKycRepository kycRepository;
    private final DeliveryPartnerDocumentRepository documentRepository;
    private final DocumentVerificationHistoryRepository historyRepository;
    private final KycPolicySettingsRepository policyRepository;
    private final ErpAuditLogRepository erpAuditLogRepository;
    private final UserRepository userRepository;
    private final DeliveryPartnerKycService kycService;
    private final KycNotificationService kycNotificationService;
    private final DocumentAccessAuditService auditService;
    private final KycProperties kycProperties;

    @Transactional(readOnly = true)
    public KycDtos.AdminKycDashboardStatsDto getDashboardStats() {
        List<DeliveryPartnerProfile> partners = partnerRepository.findAll();
        KycPolicySettings policy = kycService.getOrInitializePolicy();
        LocalDate today = LocalDate.now(ZoneId.of(kycProperties.getBusinessTimezone()));
        LocalDate soonCutoff = today.plusDays(30);

        long verified = 0;
        long pending = 0;
        long incomplete = 0;
        long rejectedOrAction = 0;
        long expiringSoon = 0;
        long expired = 0;

        for (DeliveryPartnerProfile p : partners) {
            List<DeliveryPartnerDocument> docs = documentRepository
                    .findByDeliveryPartnerIdAndActiveVersionTrueOrderByDocumentTypeAscDocumentSideAsc(p.getId());
            KycStatus status = kycService.calculateProgressAndStatus(docs, policy).overallStatus();
            switch (status) {
                case VERIFIED -> verified++;
                case PENDING_VERIFICATION, UNDER_REVIEW -> pending++;
                case REJECTED, ACTION_REQUIRED, EXPIRED -> rejectedOrAction++;
                case NOT_STARTED, INCOMPLETE -> incomplete++;
            }
            for (DeliveryPartnerDocument doc : docs) {
                if (doc.getVerificationStatus() == DocumentVerificationStatus.EXPIRED
                        || (doc.getExpiryDate() != null && doc.getExpiryDate().isBefore(today))) {
                    expired++;
                } else if (doc.getExpiryDate() != null
                        && !doc.getExpiryDate().isAfter(soonCutoff)
                        && doc.getVerificationStatus() == DocumentVerificationStatus.APPROVED) {
                    expiringSoon++;
                }
            }
        }

        return KycDtos.AdminKycDashboardStatsDto.builder()
                .totalDeliveryPartners(partners.size())
                .verifiedPartners(verified)
                .pendingVerification(pending)
                .incompleteKyc(incomplete)
                .rejectedOrActionRequired(rejectedOrAction)
                .expiringSoonDocuments(expiringSoon)
                .expiredDocuments(expired)
                .build();
    }

    @Transactional(readOnly = true)
    public PagedResponse<KycDtos.AdminKycRowDto> listPartnerKycRows(
            String filter,
            String search,
            int page,
            int size
    ) {
        List<DeliveryPartnerProfile> partners = partnerRepository.findAll();
        KycPolicySettings policy = kycService.getOrInitializePolicy();
        LocalDate today = LocalDate.now(ZoneId.of(kycProperties.getBusinessTimezone()));
        LocalDate soonCutoff = today.plusDays(30);

        String normalizedSearch = StringUtils.hasText(search) ? search.trim().toLowerCase(Locale.ROOT) : null;
        String normalizedFilter = StringUtils.hasText(filter) ? filter.trim().toUpperCase(Locale.ROOT) : "ALL";

        List<KycDtos.AdminKycRowDto> allRows = partners.stream()
                .map(p -> buildAdminRow(p, policy, today, soonCutoff))
                .filter(row -> matchesSearch(row, normalizedSearch))
                .filter(row -> matchesFilter(row, normalizedFilter))
                .sorted(Comparator.comparing(
                        KycDtos.AdminKycRowDto::getSubmittedAt,
                        Comparator.nullsLast(Comparator.reverseOrder())
                ).thenComparing(KycDtos.AdminKycRowDto::getDeliveryPartnerId))
                .toList();

        int safePage = Math.max(0, page);
        int safeSize = Math.max(1, Math.min(100, size));
        int fromIdx = Math.min(safePage * safeSize, allRows.size());
        int toIdx = Math.min(fromIdx + safeSize, allRows.size());
        List<KycDtos.AdminKycRowDto> content = allRows.subList(fromIdx, toIdx);
        int totalPages = (int) Math.ceil((double) allRows.size() / safeSize);

        return PagedResponse.<KycDtos.AdminKycRowDto>builder()
                .content(content)
                .page(safePage)
                .size(safeSize)
                .totalElements(allRows.size())
                .totalPages(totalPages)
                .last(safePage + 1 >= totalPages)
                .build();
    }

    @Transactional
    public KycDtos.KycDocumentDto approveDocument(
            Long documentId,
            Long reviewerUserId,
            String notes,
            HttpServletRequest request
    ) {
        DeliveryPartnerDocument doc = documentRepository.findWithDetailsById(documentId)
                .orElseThrow(() -> new ResourceNotFoundException("KYC document not found."));

        enforceNotSelfReview(doc, reviewerUserId);
        User reviewer = userRepository.findById(reviewerUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Reviewer user not found."));

        DocumentVerificationStatus prev = doc.getVerificationStatus();
        doc.setVerificationStatus(DocumentVerificationStatus.APPROVED);
        doc.setRejectionReason(null);
        doc.setReviewerNotes(StringUtils.hasText(notes) ? notes.trim() : "Approved after visual review");
        doc.setReviewedBy(reviewer);
        doc.setReviewedAt(Instant.now());
        doc = documentRepository.save(doc);

        recordReviewHistory(doc, "DOCUMENT_APPROVED", prev, DocumentVerificationStatus.APPROVED, reviewer, null, doc.getReviewerNotes());
        DeliveryPartnerKyc updatedKyc = kycService.recalculateOverallStatus(doc.getDeliveryPartner().getId());
        boolean overallVerified = updatedKyc.getOverallStatus() == KycStatus.VERIFIED;
        if (overallVerified) {
            updatedKyc.setVerifiedBy(reviewer);
            kycRepository.save(updatedKyc);
        }

        kycNotificationService.notifyDocumentApproved(doc, overallVerified);
        auditService.logAction(
                reviewerUserId,
                "ADMIN",
                "KYC_DOCUMENT_APPROVED",
                "DELIVERY_PARTNER_DOCUMENT",
                doc.getId(),
                "APPROVED",
                Map.of("partnerId", doc.getDeliveryPartner().getId(), "documentType", doc.getDocumentType().name()),
                request
        );

        return kycService.toDocumentDto(doc);
    }

    @Transactional
    public KycDtos.KycDocumentDto rejectDocument(
            Long documentId,
            Long reviewerUserId,
            String reason,
            String notes,
            boolean requestReplacement,
            HttpServletRequest request
    ) {
        if (!StringUtils.hasText(reason)) {
            throw new BadRequestException("A clear rejection or replacement reason is required.");
        }

        DeliveryPartnerDocument doc = documentRepository.findWithDetailsById(documentId)
                .orElseThrow(() -> new ResourceNotFoundException("KYC document not found."));

        enforceNotSelfReview(doc, reviewerUserId);
        User reviewer = userRepository.findById(reviewerUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Reviewer user not found."));

        DocumentVerificationStatus prev = doc.getVerificationStatus();
        DocumentVerificationStatus nextStatus = requestReplacement
                ? DocumentVerificationStatus.REPLACEMENT_REQUIRED
                : DocumentVerificationStatus.REJECTED;

        KycPolicySettings policy = kycService.getOrInitializePolicy();
        doc.setVerificationStatus(nextStatus);
        doc.setRejectionReason(reason.trim());
        doc.setReviewerNotes(StringUtils.hasText(notes) ? notes.trim() : null);
        doc.setReviewedBy(reviewer);
        doc.setReviewedAt(Instant.now());
        if (!requestReplacement) {
            doc.setRetentionExpiresAt(Instant.now().plus(policy.getRetentionDaysAfterRejection(), ChronoUnit.DAYS));
        }
        doc = documentRepository.save(doc);

        recordReviewHistory(
                doc,
                requestReplacement ? "REPLACEMENT_REQUESTED" : "DOCUMENT_REJECTED",
                prev,
                nextStatus,
                reviewer,
                reason.trim(),
                doc.getReviewerNotes()
        );
        kycService.recalculateOverallStatus(doc.getDeliveryPartner().getId());

        kycNotificationService.notifyDocumentRejectedOrReplacement(doc, requestReplacement);
        auditService.logAction(
                reviewerUserId,
                "ADMIN",
                requestReplacement ? "KYC_REPLACEMENT_REQUESTED" : "KYC_DOCUMENT_REJECTED",
                "DELIVERY_PARTNER_DOCUMENT",
                doc.getId(),
                nextStatus.name(),
                Map.of("partnerId", doc.getDeliveryPartner().getId(), "documentType", doc.getDocumentType().name()),
                request
        );

        return kycService.toDocumentDto(doc);
    }

    @Transactional(readOnly = true)
    public List<KycDtos.KycDocumentDto> listExpiringOrExpiredDocuments(int withinDays) {
        LocalDate cutoff = LocalDate.now(ZoneId.of(kycProperties.getBusinessTimezone()))
                .plusDays(Math.max(1, withinDays));
        return documentRepository.findExpiringOrExpiredDocuments(
                        List.of(DocumentVerificationStatus.APPROVED, DocumentVerificationStatus.EXPIRED),
                        cutoff
                ).stream()
                .map(kycService::toDocumentDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public KycDtos.KycPolicyDto getPolicy() {
        return kycService.toPolicyDto(kycService.getOrInitializePolicy());
    }

    @Transactional
    public KycDtos.KycPolicyDto updatePolicy(
            Long actorUserId,
            KycDtos.KycPolicyUpdateRequest req,
            HttpServletRequest httpRequest
    ) {
        User actor = userRepository.findById(actorUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));
        KycPolicySettings settings = kycService.getOrInitializePolicy();
        settings.setRequireAadhaarOrAltId(req.isRequireAadhaarOrAltId());
        settings.setRequirePan(req.isRequirePan());
        settings.setRequireDrivingLicence(req.isRequireDrivingLicence());
        settings.setRequireVehicleRc(req.isRequireVehicleRc());
        settings.setRequireVehicleInsurance(req.isRequireVehicleInsurance());
        settings.setRequireKycForNewPartnerAssignment(req.isRequireKycForNewPartnerAssignment());
        settings.setExistingPartnerGracePeriodDays(Math.max(0, req.getExistingPartnerGracePeriodDays()));
        settings.setRetentionDaysAfterSuperseded(Math.max(1, req.getRetentionDaysAfterSuperseded()));
        settings.setRetentionDaysAfterRejection(Math.max(1, req.getRetentionDaysAfterRejection()));
        settings.setUpdatedBy(actor);
        settings = policyRepository.save(settings);

        auditService.logAction(
                actorUserId,
                "SUPER_ADMIN",
                "KYC_POLICY_CHANGED",
                "KYC_POLICY_SETTINGS",
                settings.getId(),
                "SUCCESS",
                Map.of(
                        "requirePan", settings.isRequirePan(),
                        "requireKycForNewPartnerAssignment", settings.isRequireKycForNewPartnerAssignment(),
                        "graceDays", settings.getExistingPartnerGracePeriodDays()
                ),
                httpRequest
        );
        return kycService.toPolicyDto(settings);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getKycAuditLogs(int page, int size) {
        return erpAuditLogRepository.findByResourceTypeInOrderByCreatedAtDesc(
                        List.of("DELIVERY_PARTNER_DOCUMENT", "DELIVERY_PARTNER_KYC", "KYC_POLICY_SETTINGS", "USER_PROFILE_PHOTO"),
                        PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size)))
                ).stream()
                .map(log -> Map.<String, Object>of(
                        "id", log.getId(),
                        "actorUserId", log.getActorUser() != null ? log.getActorUser().getId() : 0L,
                        "actorName", log.getActorUser() != null ? log.getActorUser().getFullName() : "System",
                        "actorRole", log.getActorRole() != null ? log.getActorRole() : "",
                        "actionType", log.getAction(),
                        "entityType", log.getResourceType(),
                        "entityId", log.getResourceId() != null ? log.getResourceId() : 0L,
                        "reason", log.getReason() != null ? log.getReason() : "",
                        "createdAt", log.getCreatedAt()
                ))
                .toList();
    }

    private void enforceNotSelfReview(DeliveryPartnerDocument doc, Long reviewerUserId) {
        if (doc.getDeliveryPartner().getUser().getId().equals(reviewerUserId)) {
            throw new ForbiddenActionException("Reviewers cannot approve or reject their own submitted KYC documents.");
        }
    }

    private void recordReviewHistory(
            DeliveryPartnerDocument doc,
            String actionType,
            DocumentVerificationStatus prev,
            DocumentVerificationStatus next,
            User reviewer,
            String reason,
            String notes
    ) {
        DocumentVerificationHistory h = new DocumentVerificationHistory();
        h.setDocument(doc);
        h.setDeliveryPartner(doc.getDeliveryPartner());
        h.setActionType(actionType);
        h.setPreviousStatus(prev);
        h.setNewStatus(next);
        h.setReviewer(reviewer);
        h.setReviewerNameSnapshot(reviewer.getFullName());
        h.setReviewReason(reason);
        h.setReviewNotes(notes);
        historyRepository.save(h);
    }

    private KycDtos.AdminKycRowDto buildAdminRow(
            DeliveryPartnerProfile p,
            KycPolicySettings policy,
            LocalDate today,
            LocalDate soonCutoff
    ) {
        DeliveryPartnerKyc kyc = kycRepository.findByDeliveryPartnerId(p.getId()).orElse(null);
        List<DeliveryPartnerDocument> docs = documentRepository
                .findByDeliveryPartnerIdAndActiveVersionTrueOrderByDocumentTypeAscDocumentSideAsc(p.getId());
        DeliveryPartnerKycService.KycProgressCalculation calc = kycService.calculateProgressAndStatus(docs, policy);

        int expiringSoonCount = 0;
        int expiredCount = 0;
        Instant lastReviewedAt = null;
        for (DeliveryPartnerDocument d : docs) {
            if (d.getReviewedAt() != null && (lastReviewedAt == null || d.getReviewedAt().isAfter(lastReviewedAt))) {
                lastReviewedAt = d.getReviewedAt();
            }
            if (d.getVerificationStatus() == DocumentVerificationStatus.EXPIRED
                    || (d.getExpiryDate() != null && d.getExpiryDate().isBefore(today))) {
                expiredCount++;
            } else if (d.getExpiryDate() != null && !d.getExpiryDate().isAfter(soonCutoff)) {
                expiringSoonCount++;
            }
        }

        return KycDtos.AdminKycRowDto.builder()
                .deliveryPartnerId(p.getId())
                .userId(p.getUser().getId())
                .fullName(p.getUser().getFullName())
                .email(p.getUser().getEmail())
                .phoneNumber(p.getUser().getPhoneNumber())
                .profileImageUrl(p.getUser().getProfileImageUrl())
                .vehicleType(p.getVehicleType())
                .vehicleNumber(p.getVehicleNumber())
                .partnerApprovalStatus(p.getVerificationStatus())
                .overallStatus(calc.overallStatus())
                .requiredDocumentCount(calc.progress().getRequiredCount())
                .submittedDocumentCount(calc.progress().getSubmittedCount())
                .approvedDocumentCount(calc.progress().getApprovedCount())
                .pendingDocumentCount(calc.progress().getPendingCount())
                .rejectedDocumentCount(calc.progress().getRejectedCount() + calc.progress().getReplacementRequiredCount())
                .expiringSoonCount(expiringSoonCount)
                .expiredCount(expiredCount)
                .submittedAt(kyc != null ? kyc.getSubmittedAt() : null)
                .lastReviewedAt(lastReviewedAt)
                .build();
    }

    private boolean matchesSearch(KycDtos.AdminKycRowDto row, String q) {
        if (q == null) return true;
        return (row.getFullName() != null && row.getFullName().toLowerCase(Locale.ROOT).contains(q))
                || (row.getEmail() != null && row.getEmail().toLowerCase(Locale.ROOT).contains(q))
                || (row.getVehicleNumber() != null && row.getVehicleNumber().toLowerCase(Locale.ROOT).contains(q))
                || String.valueOf(row.getDeliveryPartnerId()).equals(q);
    }

    private boolean matchesFilter(KycDtos.AdminKycRowDto row, String filter) {
        return switch (filter) {
            case "PENDING" -> row.getOverallStatus() == KycStatus.PENDING_VERIFICATION
                    || row.getOverallStatus() == KycStatus.UNDER_REVIEW;
            case "VERIFIED" -> row.getOverallStatus() == KycStatus.VERIFIED;
            case "REJECTED" -> row.getOverallStatus() == KycStatus.REJECTED
                    || row.getOverallStatus() == KycStatus.ACTION_REQUIRED;
            case "INCOMPLETE" -> row.getOverallStatus() == KycStatus.NOT_STARTED
                    || row.getOverallStatus() == KycStatus.INCOMPLETE;
            case "EXPIRING_SOON" -> row.getExpiringSoonCount() > 0;
            case "EXPIRED" -> row.getExpiredCount() > 0 || row.getOverallStatus() == KycStatus.EXPIRED;
            default -> true;
        };
    }
}
