package com.freshbulk.service;

import com.freshbulk.config.KycProperties;
import com.freshbulk.entity.DeliveryPartnerDocument;
import com.freshbulk.entity.DocumentVerificationHistory;
import com.freshbulk.entity.KycReminderLog;
import com.freshbulk.enums.DocumentVerificationStatus;
import com.freshbulk.repository.DeliveryPartnerDocumentRepository;
import com.freshbulk.repository.DocumentVerificationHistoryRepository;
import com.freshbulk.repository.KycReminderLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

/**
 * Monitors Driving Licence, Insurance, Fitness Certificate, Commercial Permit, and PUC expiry dates.
 * Sends de-duplicated notifications at configurable thresholds (30, 15, 7 days), transitions
 * expired active documents without disturbing email verification or account status, and cleans
 * retention-expired inactive files.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DocumentExpiryService {

    private final DeliveryPartnerDocumentRepository documentRepository;
    private final DocumentVerificationHistoryRepository historyRepository;
    private final KycReminderLogRepository reminderLogRepository;
    private final DeliveryPartnerKycService kycService;
    private final KycNotificationService kycNotificationService;
    private final DocumentStorageService storageService;
    private final DocumentAccessAuditService auditService;
    private final KycProperties kycProperties;

    @Scheduled(cron = "${app.kyc.expiry-check-cron:0 30 1 * * *}")
    @Transactional
    public void runScheduledExpiryAndRetentionSweep() {
        int processed = checkExpiringDocuments();
        int purged = purgeExpiredRetentionDocuments();
        if (processed > 0 || purged > 0) {
            log.info("KYC expiry & retention sweep completed cleanly (reminders/transitions={}, purged={})",
                    processed, purged);
        }
    }

    @Transactional
    public int checkExpiringDocuments() {
        LocalDate today = LocalDate.now(ZoneId.of(kycProperties.getBusinessTimezone()));
        List<Integer> warningThresholds = kycProperties.getExpiryWarningDays() != null
                && !kycProperties.getExpiryWarningDays().isEmpty()
                ? kycProperties.getExpiryWarningDays().stream().sorted().toList()
                : List.of(7, 15, 30);

        int maxWarning = warningThresholds.stream().mapToInt(Integer::intValue).max().orElse(30);
        LocalDate cutoff = today.plusDays(maxWarning);

        List<DeliveryPartnerDocument> candidates = documentRepository.findExpiringOrExpiredDocuments(
                List.of(DocumentVerificationStatus.APPROVED),
                cutoff
        );

        int actionCount = 0;
        for (DeliveryPartnerDocument doc : candidates) {
            if (doc.getExpiryDate() == null) {
                continue;
            }
            int daysRemaining = (int) ChronoUnit.DAYS.between(today, doc.getExpiryDate());
            if (daysRemaining < 0) {
                doc.setVerificationStatus(DocumentVerificationStatus.EXPIRED);
                doc = documentRepository.save(doc);

                DocumentVerificationHistory hist = new DocumentVerificationHistory();
                hist.setDocument(doc);
                hist.setDeliveryPartner(doc.getDeliveryPartner());
                hist.setActionType("DOCUMENT_EXPIRED");
                hist.setPreviousStatus(DocumentVerificationStatus.APPROVED);
                hist.setNewStatus(DocumentVerificationStatus.EXPIRED);
                hist.setReviewerNameSnapshot("System Expiry Monitor");
                hist.setReviewReason("Document expiry date (" + doc.getExpiryDate() + ") has passed.");
                historyRepository.save(hist);

                kycService.recalculateOverallStatus(doc.getDeliveryPartner().getId());

                if (!reminderLogRepository.existsByDocumentIdAndReminderTypeAndThresholdDays(doc.getId(), "EXPIRED", 0)) {
                    KycReminderLog rem = new KycReminderLog();
                    rem.setDocument(doc);
                    rem.setReminderType("EXPIRED");
                    rem.setThresholdDays(0);
                    reminderLogRepository.save(rem);
                    kycNotificationService.notifyExpiryWarningOrExpired(doc, daysRemaining, true);
                }

                auditService.logAction(
                        null,
                        "SYSTEM",
                        "KYC_DOCUMENT_EXPIRED",
                        "DELIVERY_PARTNER_DOCUMENT",
                        doc.getId(),
                        "EXPIRED",
                        Map.of("documentType", doc.getDocumentType().name(), "partnerId", doc.getDeliveryPartner().getId()),
                        null
                );
                actionCount++;
            } else {
                // Find tightest matching threshold (e.g., 7, 15, 30)
                Integer matchedThreshold = null;
                for (Integer threshold : warningThresholds) {
                    if (daysRemaining <= threshold) {
                        matchedThreshold = threshold;
                        break;
                    }
                }
                if (matchedThreshold != null
                        && !reminderLogRepository.existsByDocumentIdAndReminderTypeAndThresholdDays(
                                doc.getId(), "EXPIRING_SOON", matchedThreshold)) {
                    KycReminderLog rem = new KycReminderLog();
                    rem.setDocument(doc);
                    rem.setReminderType("EXPIRING_SOON");
                    rem.setThresholdDays(matchedThreshold);
                    reminderLogRepository.save(rem);
                    kycNotificationService.notifyExpiryWarningOrExpired(doc, daysRemaining, false);
                    actionCount++;
                }
            }
        }
        return actionCount;
    }

    @Transactional
    public int purgeExpiredRetentionDocuments() {
        List<DeliveryPartnerDocument> expiredFiles = documentRepository
                .findRetentionExpiredInactiveDocuments(Instant.now());
        int purged = 0;
        for (DeliveryPartnerDocument doc : expiredFiles) {
            storageService.deleteEncryptedKycDocument(doc.getStorageKey());
            doc.setRetentionExpiresAt(null);
            documentRepository.save(doc);
            purged++;
        }
        return purged;
    }
}
