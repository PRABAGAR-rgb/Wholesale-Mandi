package com.freshbulk.service;

import com.freshbulk.dto.kyc.KycDtos;
import com.freshbulk.entity.DeliveryPartnerDocument;
import com.freshbulk.entity.DeliveryPartnerProfile;
import com.freshbulk.entity.DocumentVerificationHistory;
import com.freshbulk.entity.KycPolicySettings;
import com.freshbulk.enums.DocumentSide;
import com.freshbulk.enums.DocumentVerificationStatus;
import com.freshbulk.enums.KycDocumentType;
import com.freshbulk.exception.BadRequestException;
import com.freshbulk.exception.ForbiddenActionException;
import com.freshbulk.exception.ResourceNotFoundException;
import com.freshbulk.repository.DeliveryPartnerDocumentRepository;
import com.freshbulk.repository.DeliveryPartnerProfileRepository;
import com.freshbulk.repository.DocumentVerificationHistoryRepository;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class KycDocumentService {

    private final DeliveryPartnerProfileRepository partnerRepository;
    private final DeliveryPartnerDocumentRepository documentRepository;
    private final DocumentVerificationHistoryRepository historyRepository;
    private final DocumentStorageService storageService;
    private final SensitiveDataEncryptionService encryptionService;
    private final DeliveryPartnerKycService kycService;
    private final DocumentAccessAuditService auditService;

    @Transactional(readOnly = true)
    public List<KycDtos.KycDocumentDto> listOwnActiveDocuments(Long userId) {
        DeliveryPartnerProfile partner = partnerRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Delivery partner profile not found."));
        return documentRepository
                .findByDeliveryPartnerIdAndActiveVersionTrueOrderByDocumentTypeAscDocumentSideAsc(partner.getId())
                .stream()
                .map(kycService::toDocumentDto)
                .toList();
    }

    @Transactional
    public KycDtos.KycDocumentDto uploadNewDocument(
            Long userId,
            KycDocumentType documentType,
            DocumentSide side,
            String documentNumberInput,
            String holderName,
            LocalDate issueDate,
            LocalDate expiryDate,
            MultipartFile file,
            HttpServletRequest request
    ) {
        DeliveryPartnerProfile partner = partnerRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Delivery partner profile not found."));

        DocumentSide effectiveSide = side != null ? side : DocumentSide.SINGLE;
        DeliveryPartnerDocument existing = documentRepository
                .findByDeliveryPartnerIdAndDocumentTypeAndDocumentSideAndActiveVersionTrue(
                        partner.getId(), documentType, effectiveSide
                )
                .orElse(null);

        return persistOrReplace(
                partner,
                existing,
                documentType,
                effectiveSide,
                documentNumberInput,
                holderName,
                issueDate,
                expiryDate,
                file,
                request
        );
    }

    @Transactional
    public KycDtos.KycDocumentDto replaceDocumentById(
            Long userId,
            Long documentId,
            String documentNumberInput,
            String holderName,
            LocalDate issueDate,
            LocalDate expiryDate,
            MultipartFile file,
            HttpServletRequest request
    ) {
        DeliveryPartnerDocument existing = documentRepository.findWithDetailsById(documentId)
                .orElseThrow(() -> new ResourceNotFoundException("KYC document not found."));

        DeliveryPartnerProfile partner = existing.getDeliveryPartner();
        if (!partner.getUser().getId().equals(userId)) {
            throw new ForbiddenActionException("You are not authorized to replace another partner's KYC document.");
        }

        return persistOrReplace(
                partner,
                existing,
                existing.getDocumentType(),
                existing.getDocumentSide(),
                documentNumberInput,
                holderName,
                issueDate,
                expiryDate,
                file,
                request
        );
    }

    private KycDtos.KycDocumentDto persistOrReplace(
            DeliveryPartnerProfile partner,
            DeliveryPartnerDocument existing,
            KycDocumentType docType,
            DocumentSide docSide,
            String documentNumberInput,
            String holderName,
            LocalDate issueDate,
            LocalDate expiryDate,
            MultipartFile file,
            HttpServletRequest request
    ) {
        if (issueDate != null && expiryDate != null && !expiryDate.isAfter(issueDate)) {
            throw new BadRequestException("Document expiry date must be after issue date.");
        }

        IdentifierTuple idTuple = processAndProtectIdentifier(docType, documentNumberInput);
        DocumentStorageService.StoredEncryptedDocument stored = storageService.storeKycDocument(docType, file);

        DeliveryPartnerDocument doc = new DeliveryPartnerDocument();
        doc.setDeliveryPartner(partner);
        doc.setDocumentType(docType);
        doc.setDocumentSide(docSide);
        doc.setMaskedDocumentNumber(idTuple.maskedNumber());
        doc.setEncryptedDocumentNumber(idTuple.encryptedNumber());
        doc.setDocumentHolderName(StringUtils.hasText(holderName) ? holderName.trim() : null);
        doc.setStorageKey(stored.storageKey());
        doc.setOriginalFilenameSanitized(stored.sanitizedFilename());
        doc.setContentType(stored.contentType());
        doc.setFileSize(stored.fileSize());
        doc.setFileChecksum(stored.sha256Checksum());
        doc.setIssueDate(issueDate);
        doc.setExpiryDate(expiryDate);
        doc.setVerificationStatus(DocumentVerificationStatus.DRAFT);
        doc.setActiveVersion(true);

        doc = documentRepository.save(doc);

        boolean replacing = existing != null;
        if (existing != null) {
            KycPolicySettings policy = kycService.getOrInitializePolicy();
            Instant now = Instant.now();
            existing.setActiveVersion(false);
            existing.setReplacedByDocumentId(doc.getId());
            existing.setSupersededAt(now);
            existing.setRetentionExpiresAt(now.plus(policy.getRetentionDaysAfterSuperseded(), ChronoUnit.DAYS));
            documentRepository.save(existing);
        }

        DocumentVerificationHistory hist = new DocumentVerificationHistory();
        hist.setDocument(doc);
        hist.setDeliveryPartner(partner);
        hist.setActionType(replacing ? "DOCUMENT_REPLACED" : "DOCUMENT_UPLOADED");
        hist.setPreviousStatus(existing != null ? existing.getVerificationStatus() : null);
        hist.setNewStatus(DocumentVerificationStatus.DRAFT);
        hist.setReviewer(partner.getUser());
        hist.setReviewerNameSnapshot(partner.getUser().getFullName());
        hist.setReviewNotes(replacing ? "Replacement document uploaded as draft" : "Document uploaded as draft");
        historyRepository.save(hist);

        kycService.recalculateOverallStatus(partner.getId());

        auditService.logAction(
                partner.getUser().getId(),
                "DELIVERY_PARTNER",
                replacing ? "KYC_DOCUMENT_REPLACED" : "KYC_DOCUMENT_UPLOADED",
                "DELIVERY_PARTNER_DOCUMENT",
                doc.getId(),
                "SUCCESS",
                Map.of(
                        "documentType", docType.name(),
                        "documentSide", docSide.name(),
                        "contentType", doc.getContentType()
                ),
                request
        );

        return kycService.toDocumentDto(doc);
    }

    @Transactional
    public void deleteOwnDraftDocument(Long userId, Long documentId, HttpServletRequest request) {
        DeliveryPartnerDocument doc = documentRepository.findWithDetailsById(documentId)
                .orElseThrow(() -> new ResourceNotFoundException("KYC document not found."));

        if (!doc.getDeliveryPartner().getUser().getId().equals(userId)) {
            throw new ForbiddenActionException("You are not authorized to delete another partner's document.");
        }
        if (doc.getVerificationStatus() != DocumentVerificationStatus.DRAFT
                && doc.getVerificationStatus() != DocumentVerificationStatus.REJECTED
                && doc.getVerificationStatus() != DocumentVerificationStatus.REPLACEMENT_REQUIRED) {
            throw new BadRequestException("Only draft, rejected, or replacement-required documents can be removed.");
        }

        String storageKey = doc.getStorageKey();
        Long partnerId = doc.getDeliveryPartner().getId();
        String docType = doc.getDocumentType().name();

        doc.setActiveVersion(false);
        doc.setSupersededAt(Instant.now());
        doc.setRetentionExpiresAt(Instant.now());
        documentRepository.save(doc);

        storageService.deleteEncryptedKycDocument(storageKey);
        kycService.recalculateOverallStatus(partnerId);

        auditService.logAction(
                userId,
                "DELIVERY_PARTNER",
                "KYC_DOCUMENT_REMOVED",
                "DELIVERY_PARTNER_DOCUMENT",
                documentId,
                "SUCCESS",
                Map.of("documentType", docType),
                request
        );
    }

    @Transactional
    public DocumentPreviewPayload loadDocumentPreview(
            Long documentId,
            Long requesterUserId,
            String requesterRoleLabel,
            boolean privilegedReviewer,
            HttpServletRequest request
    ) {
        DeliveryPartnerDocument doc = documentRepository.findWithDetailsById(documentId)
                .orElseThrow(() -> new ResourceNotFoundException("KYC document not found."));

        Long ownerUserId = doc.getDeliveryPartner().getUser().getId();
        boolean isOwner = ownerUserId.equals(requesterUserId);
        if (!isOwner && !privilegedReviewer) {
            throw new ForbiddenActionException("Access denied to confidential KYC document.");
        }

        byte[] decryptedBytes = storageService.loadDecryptedKycDocument(doc.getStorageKey());
        auditService.logAction(
                requesterUserId,
                requesterRoleLabel,
                "KYC_DOCUMENT_VIEWED",
                "DELIVERY_PARTNER_DOCUMENT",
                doc.getId(),
                "SUCCESS",
                Map.of("documentType", doc.getDocumentType().name(), "ownerPartnerId", doc.getDeliveryPartner().getId()),
                request
        );

        return new DocumentPreviewPayload(decryptedBytes, doc.getContentType(), doc.getOriginalFilenameSanitized());
    }

    private IdentifierTuple processAndProtectIdentifier(KycDocumentType docType, String rawInput) {
        if (!StringUtils.hasText(rawInput)) {
            return new IdentifierTuple(null, null);
        }
        return switch (docType) {
            case AADHAAR_CARD -> {
                // Privacy by design: never store the full 12-digit Aadhaar number in database
                String masked = encryptionService.formatAndValidateAadhaarLast4(rawInput);
                yield new IdentifierTuple(masked, null);
            }
            case PAN_CARD -> {
                String normalizedPan = encryptionService.normalizeAndValidatePan(rawInput);
                yield new IdentifierTuple(
                        encryptionService.maskPan(normalizedPan),
                        encryptionService.encryptString(normalizedPan)
                );
            }
            default -> {
                String normalized = rawInput.trim().toUpperCase();
                yield new IdentifierTuple(
                        encryptionService.maskIdentifier(normalized),
                        encryptionService.encryptString(normalized)
                );
            }
        };
    }

    private record IdentifierTuple(String maskedNumber, String encryptedNumber) {
    }

    public record DocumentPreviewPayload(byte[] bytes, String contentType, String filename) {
    }
}
