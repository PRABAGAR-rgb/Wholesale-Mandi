package com.freshbulk.intelligence.service;

import com.freshbulk.analytics.service.*;
import com.freshbulk.config.AnalyticsProperties;
import com.freshbulk.entity.BusinessAnomaly;
import com.freshbulk.entity.SmartAlert;
import com.freshbulk.enums.AlertStatus;
import com.freshbulk.enums.AnomalySeverity;
import com.freshbulk.exception.ResourceNotFoundException;
import com.freshbulk.intelligence.dto.IntelligenceDtos;
import com.freshbulk.repository.BusinessAnomalyRepository;
import com.freshbulk.repository.SmartAlertRepository;
import com.freshbulk.service.BusinessSettingsService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
@RequiredArgsConstructor
public class SmartAlertService {

    private final ExecutiveDashboardService dashboardService;
    private final InventoryAnalyticsService inventoryAnalyticsService;
    private final PaymentAnalyticsService paymentAnalyticsService;
    private final DeliveryAnalyticsService deliveryAnalyticsService;
    private final WastageAnalyticsService wastageAnalyticsService;
    private final BusinessAnomalyRepository anomalyRepository;
    private final SmartAlertRepository smartAlertRepository;
    private final AnalyticsProperties analyticsProperties;
    private final BusinessSettingsService settingsService;

    @Transactional
    public List<IntelligenceDtos.SmartAlertDto> scanAndGenerateAlerts() {
        LocalDate today = LocalDate.now(settingsService.getConfiguredZone());
        if (!analyticsProperties.isSmartAlertsEnabled()) {
            return getAlerts(null);
        }

        var exec = dashboardService.getExecutiveDashboard("TODAY", today, today);
        var inv = inventoryAnalyticsService.getInventoryAnalytics();
        var pay = paymentAnalyticsService.getPaymentAnalytics(today.minusDays(6), today);
        var del = deliveryAnalyticsService.getDeliveryAnalytics(today.minusDays(6), today);
        var wast = wastageAnalyticsService.getWastageAnalytics(today.minusDays(6), today);

        if (inv.getOutOfStockSkus() > 0) {
            recordAnomalyAndAlert(
                    "STOCKOUT_ALERT:" + today,
                    "INVENTORY",
                    AnomalySeverity.CRITICAL,
                    "Out-of-Stock SKUs Detected",
                    inv.getOutOfStockSkus() + " active vegetable SKU(s) currently have zero sellable stock.",
                    "Review Smart Replenishment recommendations and create Draft Purchase Orders.",
                    "INVENTORY", null, "OUT_OF_STOCK_SKUS",
                    BigDecimal.ZERO, BigDecimal.valueOf(inv.getOutOfStockSkus())
            );
        }

        if (inv.getExpiringWithin3DaysCount() > 0) {
            recordAnomalyAndAlert(
                    "EXPIRY_RISK_3D:" + today,
                    "EXPIRY_RISK",
                    AnomalySeverity.WARNING,
                    "Batches Nearing Expiry Within 72 Hours",
                    inv.getExpiringWithin3DaysCount() + " batch(es) will expire within 3 days.",
                    "Inspect FEFO queue & apply clearance offers on Inventory Risk page.",
                    "INVENTORY", null, "EXPIRING_BATCHES_3D",
                    BigDecimal.ZERO, BigDecimal.valueOf(inv.getExpiringWithin3DaysCount())
            );
        }

        if (wast.getWastagePctOfStockMoved().compareTo(new BigDecimal("8.00")) > 0) {
            recordAnomalyAndAlert(
                    "WASTAGE_SPIKE:" + today,
                    "WASTAGE_SPIKE",
                    AnomalySeverity.WARNING,
                    "Weekly Wastage Rate Above 8% Threshold",
                    "7-day spoilage rate reached " + wast.getWastagePctOfStockMoved() + "% (Rs. " + wast.getTotalWastageCost() + ").",
                    "Audit supplier cold-chain quality & storage instructions.",
                    "WASTAGE", null, "WASTAGE_RATE_PCT",
                    new BigDecimal("5.00"), wast.getWastagePctOfStockMoved()
            );
        }

        if (pay.getTotalPaymentAttempts() >= 5 && pay.getSuccessRatePct().compareTo(new BigDecimal("85.00")) < 0) {
            recordAnomalyAndAlert(
                    "PAYMENT_FAILURE_SPIKE:" + today,
                    "PAYMENTS",
                    AnomalySeverity.CRITICAL,
                    "Payment Gateway Success Rate Dropped Below 85%",
                    "7-day payment capture success rate is " + pay.getSuccessRatePct() + "% (" + pay.getFailedPayments() + " failures).",
                    "Inspect Razorpay reconciliation & webhook logs.",
                    "PAYMENT", null, "PAYMENT_SUCCESS_RATE_PCT",
                    new BigDecimal("95.00"), pay.getSuccessRatePct()
            );
        }

        if (del.getDeliveredCount() >= 3 && del.getOnTimeRatePct().compareTo(new BigDecimal("85.00")) < 0) {
            recordAnomalyAndAlert(
                    "DELIVERY_DELAY_SPIKE:" + today,
                    "DELIVERY",
                    AnomalySeverity.WARNING,
                    "On-Time Delivery Rate Below 85%",
                    "7-day on-time SLA fulfillment is " + del.getOnTimeRatePct() + "%.",
                    "Review route load & partner capacity in Delivery Analytics.",
                    "DELIVERY", null, "ON_TIME_DELIVERY_PCT",
                    new BigDecimal("92.00"), del.getOnTimeRatePct()
            );
        }

        if (exec.getPendingCodSettlementAmount().compareTo(new BigDecimal("10000.00")) > 0) {
            recordAnomalyAndAlert(
                    "COD_SETTLEMENT_PENDING:" + today,
                    "COD_SETTLEMENT",
                    AnomalySeverity.INFO,
                    "High Pending COD Cash Settlement",
                    "Unsettled COD collections total Rs. " + exec.getPendingCodSettlementAmount() + ".",
                    "Verify partner cash deposits and approve COD settlements.",
                    "COD", null, "PENDING_COD_AMOUNT",
                    BigDecimal.ZERO, exec.getPendingCodSettlementAmount()
            );
        }

        return getAlerts(null);
    }

    @Transactional(readOnly = true)
    public List<IntelligenceDtos.SmartAlertDto> getAlerts(AlertStatus status) {
        List<SmartAlert> rows = status != null
                ? smartAlertRepository.findByAlertStatusInOrderByCreatedAtDesc(List.of(status))
                : smartAlertRepository.findTop100ByOrderByCreatedAtDesc();
        return rows.stream().map(this::toDto).toList();
    }

    @Transactional(readOnly = true)
    public List<IntelligenceDtos.BusinessAnomalyDto> getAnomalies() {
        return anomalyRepository.findTop100ByOrderByDetectedAtDesc().stream()
                .map(a -> IntelligenceDtos.BusinessAnomalyDto.builder()
                        .anomalyCode(a.getAnomalyCode())
                        .anomalyType(a.getAnomalyType())
                        .severity(a.getSeverity().name())
                        .entityType(a.getEntityType())
                        .entityId(a.getEntityId())
                        .metricName(a.getMetricName())
                        .expectedValue(a.getExpectedValue())
                        .observedValue(a.getObservedValue())
                        .deviationPct(a.getDeviationPct())
                        .summary(a.getSummary())
                        .detectedAt(a.getDetectedAt())
                        .build())
                .toList();
    }

    @Transactional
    public IntelligenceDtos.SmartAlertDto updateAlertStatus(
            Long alertId, AlertStatus nextStatus, IntelligenceDtos.AlertActionRequest req, Long actorUserId
    ) {
        SmartAlert alert = smartAlertRepository.findById(alertId)
                .orElseThrow(() -> new ResourceNotFoundException("Smart alert not found: " + alertId));
        alert.setAlertStatus(nextStatus);
        if (nextStatus == AlertStatus.ACKNOWLEDGED) {
            alert.setAcknowledgedBy(actorUserId);
            alert.setAcknowledgedAt(Instant.now());
        } else if (nextStatus == AlertStatus.RESOLVED || nextStatus == AlertStatus.DISMISSED) {
            alert.setResolvedBy(actorUserId);
            alert.setResolvedAt(Instant.now());
            alert.setResolutionNotes(req != null ? req.getNotes() : null);
        }
        return toDto(smartAlertRepository.save(alert));
    }

    private void recordAnomalyAndAlert(
            String dedupKey, String category, AnomalySeverity severity, String title,
            String description, String action, String entityType, Long entityId,
            String metricName, BigDecimal expected, BigDecimal observed
    ) {
        Instant now = Instant.now();
        Optional<SmartAlert> existing = smartAlertRepository.findTopByDedupKeyOrderByCreatedAtDesc(dedupKey);
        if (existing.isPresent()) {
            SmartAlert prev = existing.get();
            if (prev.getAlertStatus() == AlertStatus.OPEN || prev.getAlertStatus() == AlertStatus.ACKNOWLEDGED
                    || (prev.getCooldownUntil() != null && prev.getCooldownUntil().isAfter(now))) {
                return;
            }
        }

        BigDecimal deviation = expected.compareTo(BigDecimal.ZERO) != 0
                ? observed.subtract(expected).multiply(BigDecimal.valueOf(100)).divide(expected.abs(), 2, RoundingMode.HALF_UP)
                : BigDecimal.valueOf(100).setScale(2, RoundingMode.HALF_UP);

        anomalyRepository.save(BusinessAnomaly.builder()
                .anomalyCode("ANM-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .anomalyType(category)
                .severity(severity)
                .entityType(entityType)
                .entityId(entityId)
                .metricName(metricName)
                .expectedValue(expected)
                .observedValue(observed)
                .deviationPct(deviation)
                .summary(description)
                .detectedAt(now)
                .build());

        smartAlertRepository.save(SmartAlert.builder()
                .alertCode("ALT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .dedupKey(dedupKey)
                .category(category)
                .severity(severity)
                .title(title)
                .description(description)
                .recommendedAction(action)
                .relatedEntityType(entityType)
                .relatedEntityId(entityId)
                .alertStatus(AlertStatus.OPEN)
                .cooldownUntil(now.plus(analyticsProperties.getAlertCooldownHours(), ChronoUnit.HOURS))
                .build());
    }

    private IntelligenceDtos.SmartAlertDto toDto(SmartAlert a) {
        return IntelligenceDtos.SmartAlertDto.builder()
                .id(a.getId())
                .alertCode(a.getAlertCode())
                .category(a.getCategory())
                .severity(a.getSeverity().name())
                .title(a.getTitle())
                .description(a.getDescription())
                .recommendedAction(a.getRecommendedAction())
                .relatedEntityType(a.getRelatedEntityType())
                .relatedEntityId(a.getRelatedEntityId())
                .status(a.getAlertStatus().name())
                .createdAt(a.getCreatedAt())
                .acknowledgedAt(a.getAcknowledgedAt())
                .resolvedAt(a.getResolvedAt())
                .resolutionNotes(a.getResolutionNotes())
                .build();
    }
}
