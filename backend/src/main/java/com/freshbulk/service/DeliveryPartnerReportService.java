package com.freshbulk.service;

import com.freshbulk.dto.common.PagedResponse;
import com.freshbulk.dto.delivery.DeliveryPartnerReportDtos;
import com.freshbulk.dto.delivery.DeliveryPartnerReportDtos.CodSettlementFilter;
import com.freshbulk.dto.delivery.DeliveryPartnerReportDtos.DatePreset;
import com.freshbulk.dto.delivery.DeliveryPartnerReportDtos.DeliveryPartnerReportResponseDto;
import com.freshbulk.dto.delivery.DeliveryPartnerReportDtos.DeliveryPartnerReportSummaryDto;
import com.freshbulk.dto.delivery.DeliveryPartnerReportDtos.DeliveryReportAuditLogDto;
import com.freshbulk.dto.delivery.DeliveryPartnerReportDtos.DeliveryReportOrderItemDto;
import com.freshbulk.dto.delivery.DeliveryPartnerReportDtos.DeliveryReportSettlementDto;
import com.freshbulk.dto.delivery.DeliveryPartnerReportDtos.ReportFilter;
import com.freshbulk.entity.CodCollection;
import com.freshbulk.entity.CodSettlement;
import com.freshbulk.entity.CodSettlementAllocation;
import com.freshbulk.entity.CustomerProfile;
import com.freshbulk.entity.Delivery;
import com.freshbulk.entity.DeliveryPartnerProfile;
import com.freshbulk.entity.ErpAuditLog;
import com.freshbulk.entity.Order;
import com.freshbulk.entity.OrderItem;
import com.freshbulk.enums.CodSettlementStatus;
import com.freshbulk.enums.DeliveryStatus;
import com.freshbulk.enums.OrderStatus;
import com.freshbulk.enums.PaymentMethod;
import com.freshbulk.exception.BadRequestException;
import com.freshbulk.exception.ForbiddenActionException;
import com.freshbulk.exception.ResourceNotFoundException;
import com.freshbulk.repository.CodCollectionRepository;
import com.freshbulk.repository.CodSettlementAllocationRepository;
import com.freshbulk.repository.CodSettlementRepository;
import com.freshbulk.repository.CustomerProfileRepository;
import com.freshbulk.repository.DeliveryPartnerProfileRepository;
import com.freshbulk.repository.DeliveryRepository;
import com.freshbulk.repository.ErpAuditLogRepository;
import com.freshbulk.repository.OrderItemRepository;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Generates read-only, BigDecimal-accurate delivery history and COD reconciliation reports
 * strictly scoped to the assigned delivery partner, separating online-paid/credit orders
 * from Cash-on-Delivery cash accountability.
 */
@Service
@RequiredArgsConstructor
public class DeliveryPartnerReportService {

    public static final String AUDIT_RESOURCE_TYPE = "DELIVERY_PARTNER_REPORT";
    public static final String BUSINESS_NAME = "Arun Wholesale Mandi";
    public static final String BRAND_TAGLINE = "FreshBulk - Fresh Vegetables. Better Prices.";

    private final DeliveryPartnerProfileRepository partnerProfileRepository;
    private final DeliveryRepository deliveryRepository;
    private final OrderItemRepository orderItemRepository;
    private final CustomerProfileRepository customerProfileRepository;
    private final CodCollectionRepository codCollectionRepository;
    private final CodSettlementAllocationRepository codSettlementAllocationRepository;
    private final CodSettlementRepository codSettlementRepository;
    private final BusinessSettingsService businessSettingsService;
    private final ErpNumberService erpNumberService;
    private final ErpAuditService erpAuditService;
    private final ErpAuditLogRepository erpAuditLogRepository;

    @Transactional(readOnly = true)
    public DeliveryPartnerReportResponseDto buildReportForPartnerUser(Long partnerUserId, ReportFilter filter) {
        DeliveryPartnerProfile partner = partnerProfileRepository.findByUserId(partnerUserId)
                .orElseThrow(() -> new ForbiddenActionException("Delivery partner profile not found."));
        return buildReportForPartner(partner, filter);
    }

    @Transactional(readOnly = true)
    public DeliveryPartnerReportResponseDto buildReportForPartnerId(Long partnerProfileId, ReportFilter filter) {
        DeliveryPartnerProfile partner = partnerProfileRepository.findById(partnerProfileId)
                .orElseThrow(() -> new ResourceNotFoundException("Delivery partner not found: " + partnerProfileId));
        return buildReportForPartner(partner, filter);
    }

    @Transactional
    public void recordExportAudit(
            Long actorUserId,
            String actorRole,
            String formatOrAction,
            DeliveryPartnerReportResponseDto report,
            HttpServletRequest request
    ) {
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("reportId", report.getReportId());
        metadata.put("format", formatOrAction);
        metadata.put("deliveryPartnerId", report.getDeliveryPartnerId());
        metadata.put("deliveryPartnerCode", report.getDeliveryPartnerCode());
        metadata.put("datePreset", report.getSelectedDatePreset());
        metadata.put("dateRange", report.getSelectedDateRangeLabel());
        metadata.put("filters", report.getAppliedFiltersSummary());
        metadata.put("orderCount", report.getSummary().getTotalOrders());
        metadata.put("totalOrderValue", report.getSummary().getTotalOrderValue());
        metadata.put("totalCodCollected", report.getSummary().getTotalCodCollected());
        metadata.put("totalSettledAmount", report.getSummary().getTotalSettledAmount());
        metadata.put("pendingSettlementAmount", report.getSummary().getPendingSettlementAmount());

        String action = "PRINT".equalsIgnoreCase(formatOrAction)
                ? "DELIVERY_REPORT_PRINTED"
                : "DELIVERY_REPORT_EXPORTED";

        erpAuditService.record(
                actorUserId,
                actorRole,
                action,
                AUDIT_RESOURCE_TYPE,
                report.getDeliveryPartnerId(),
                null,
                metadata,
                "Exported delivery partner report (" + formatOrAction + ") - " + report.getReportId(),
                request
        );
    }

    @Transactional(readOnly = true)
    public PagedResponse<DeliveryReportAuditLogDto> getAuditLogs(Long partnerProfileId, int page, int size) {
        Page<ErpAuditLog> logs = partnerProfileId != null
                ? erpAuditLogRepository.findByResourceTypeAndResourceIdOrderByCreatedAtDesc(
                        AUDIT_RESOURCE_TYPE, partnerProfileId, PageRequest.of(page, size))
                : erpAuditLogRepository.findByResourceTypeInOrderByCreatedAtDesc(
                        List.of(AUDIT_RESOURCE_TYPE), PageRequest.of(page, size));
        return PagedResponse.from(logs.map(l -> DeliveryReportAuditLogDto.builder()
                .id(l.getId())
                .actorName(l.getActorUser() != null ? l.getActorUser().getFullName() : "System")
                .actorRole(l.getActorRole())
                .action(l.getAction())
                .deliveryPartnerId(l.getResourceId())
                .detailsJson(l.getNewValue())
                .reason(l.getReason())
                .ipAddress(l.getIpAddress())
                .createdAt(l.getCreatedAt())
                .build()));
    }

    private DeliveryPartnerReportResponseDto buildReportForPartner(DeliveryPartnerProfile partner, ReportFilter rawFilter) {
        ReportFilter filter = rawFilter != null ? rawFilter : ReportFilter.builder().datePreset(DatePreset.ALL_TIME).build();
        ZoneId zone = resolveZone();
        ResolvedRange range = resolveDateRange(filter.getDatePreset(), filter.getFromDate(), filter.getToDate(), zone);

        List<Delivery> allDeliveries = deliveryRepository.findByDeliveryPartnerIdOrderByCreatedAtDesc(partner.getId());
        List<Long> orderIds = allDeliveries.stream()
                .map(d -> d.getOrder().getId())
                .distinct()
                .toList();

        Map<Long, List<OrderItem>> itemsByOrderId = orderIds.isEmpty()
                ? Map.of()
                : orderItemRepository.findByOrderIdInOrderByOrderIdAscIdAsc(orderIds).stream()
                        .collect(Collectors.groupingBy(oi -> oi.getOrder().getId()));

        List<Long> customerUserIds = allDeliveries.stream()
                .map(d -> d.getOrder().getCustomer().getId())
                .distinct()
                .toList();
        Map<Long, CustomerProfile> customerProfileByUserId = customerUserIds.isEmpty()
                ? Map.of()
                : customerProfileRepository.findByUserIdIn(customerUserIds).stream()
                        .collect(Collectors.toMap(cp -> cp.getUser().getId(), cp -> cp, (a, b) -> a));

        Map<Long, CodCollection> collectionByDeliveryId = codCollectionRepository
                .findByDeliveryPartnerIdOrderByCollectedAtDesc(partner.getId()).stream()
                .collect(Collectors.toMap(c -> c.getDelivery().getId(), c -> c, (a, b) -> a));

        List<CodSettlementAllocation> allAllocations = codSettlementAllocationRepository
                .findByCodCollectionDeliveryPartnerId(partner.getId());
        Map<Long, List<CodSettlementAllocation>> allocationsByCollectionId = allAllocations.stream()
                .collect(Collectors.groupingBy(a -> a.getCodCollection().getId()));
        Map<Long, Set<String>> orderNumbersBySettlementId = new HashMap<>();
        for (CodSettlementAllocation alloc : allAllocations) {
            if (alloc.getSettlement() != null && alloc.getCodCollection() != null && alloc.getCodCollection().getOrder() != null) {
                orderNumbersBySettlementId
                        .computeIfAbsent(alloc.getSettlement().getId(), k -> new LinkedHashSet<>())
                        .add(alloc.getCodCollection().getOrder().getOrderNumber());
            }
        }

        List<DeliveryReportOrderItemDto> matchedRows = new ArrayList<>();
        Set<Long> matchedSettlementIds = new LinkedHashSet<>();

        long deliveredCount = 0;
        long cancelledCount = 0;
        long activeOrOtherCount = 0;
        BigDecimal totalOrderValue = zero();

        long onlinePaidOrderCount = 0;
        BigDecimal onlinePaidOrderValue = zero();
        long creditOrderCount = 0;
        BigDecimal creditOrderValue = zero();
        long codOrderCount = 0;
        BigDecimal codOrderValue = zero();

        BigDecimal totalCodCollected = zero();
        BigDecimal totalSettledAmount = zero();
        BigDecimal pendingSettlementAmount = zero();

        for (Delivery d : allDeliveries) {
            Order order = d.getOrder();
            Instant placedAt = order.getPlacedAt() != null ? order.getPlacedAt() : d.getCreatedAt();
            LocalDate orderLocalDate = placedAt.atZone(zone).toLocalDate();

            if (range.fromDate() != null && orderLocalDate.isBefore(range.fromDate())) {
                continue;
            }
            if (range.toDate() != null && orderLocalDate.isAfter(range.toDate())) {
                continue;
            }
            if (filter.getDeliveryStatus() != null && d.getDeliveryStatus() != filter.getDeliveryStatus()) {
                continue;
            }
            PaymentMethod pm = order.getPaymentMethod() != null ? order.getPaymentMethod() : PaymentMethod.CASH_ON_DELIVERY;
            if (filter.getPaymentMethod() != null && pm != filter.getPaymentMethod()) {
                continue;
            }

            boolean isCodOrder = (pm == PaymentMethod.CASH_ON_DELIVERY || pm == PaymentMethod.CASH);
            BigDecimal orderAmt = scale2(order.getTotalAmount());
            CodCollection col = isCodOrder ? collectionByDeliveryId.get(d.getId()) : null;

            BigDecimal codExpected = isCodOrder
                    ? scale2(col != null ? col.getExpectedAmount()
                    : (d.getCodExpectedAmount() != null && d.getCodExpectedAmount().compareTo(BigDecimal.ZERO) > 0
                    ? d.getCodExpectedAmount() : orderAmt))
                    : zero();

            BigDecimal collectedCod = zero();
            if (isCodOrder) {
                if (col != null) {
                    collectedCod = scale2(col.getCollectedAmount());
                } else if (d.getCodCollectedAmount() != null && d.getCodCollectedAmount().compareTo(BigDecimal.ZERO) > 0) {
                    collectedCod = scale2(d.getCodCollectedAmount());
                }
            }

            BigDecimal rowSettled = zero();
            String rowSettlementStatus;
            String settlementRef = null;
            LocalDate settlementDate = null;

            if (!isCodOrder) {
                rowSettlementStatus = "NON_COD";
            } else if (col == null) {
                boolean isCancelled = d.getDeliveryStatus() == DeliveryStatus.CANCELLED
                        || order.getOrderStatus() == OrderStatus.CANCELLED;
                rowSettlementStatus = isCancelled ? "CANCELLED" : "UNCOLLECTED";
            } else {
                List<CodSettlementAllocation> allocs = allocationsByCollectionId.getOrDefault(col.getId(), List.of());
                boolean hasReversed = false;
                boolean hasDisputed = false;
                CodSettlement primarySettlement = null;

                for (CodSettlementAllocation alloc : allocs) {
                    CodSettlement st = alloc.getSettlement();
                    if (st == null) continue;
                    primarySettlement = st;
                    if (st.getStatus() == CodSettlementStatus.REVERSED) {
                        hasReversed = true;
                        continue;
                    }
                    if (st.getStatus() == CodSettlementStatus.DISPUTED) {
                        hasDisputed = true;
                        continue;
                    }
                    if (st.getStatus() == CodSettlementStatus.SETTLED
                            || st.getStatus() == CodSettlementStatus.PARTIALLY_SETTLED) {
                        BigDecimal share;
                        if (st.getTotalCollectedAmount() != null
                                && st.getTotalCollectedAmount().compareTo(BigDecimal.ZERO) > 0
                                && st.getSettledAmount() != null
                                && st.getSettledAmount().compareTo(st.getTotalCollectedAmount()) < 0) {
                            share = scale2(alloc.getAllocatedAmount())
                                    .multiply(scale2(st.getSettledAmount()))
                                    .divide(scale2(st.getTotalCollectedAmount()), 2, RoundingMode.HALF_UP);
                        } else {
                            share = scale2(alloc.getAllocatedAmount());
                        }
                        rowSettled = rowSettled.add(share);
                    }
                }
                if (rowSettled.compareTo(collectedCod) > 0) {
                    rowSettled = collectedCod;
                }
                if (primarySettlement != null) {
                    settlementRef = primarySettlement.getSettlementReference();
                    settlementDate = primarySettlement.getSettlementDate();
                    matchedSettlementIds.add(primarySettlement.getId());
                }

                BigDecimal rowPendingPreview = collectedCod.subtract(rowSettled).max(BigDecimal.ZERO);
                if (hasReversed && rowSettled.compareTo(BigDecimal.ZERO) == 0) {
                    rowSettlementStatus = "REVERSED";
                } else if (hasDisputed && rowSettled.compareTo(BigDecimal.ZERO) == 0) {
                    rowSettlementStatus = "DISPUTED";
                } else if (collectedCod.compareTo(BigDecimal.ZERO) > 0 && rowPendingPreview.compareTo(BigDecimal.ZERO) == 0) {
                    rowSettlementStatus = "SETTLED";
                } else if (rowSettled.compareTo(BigDecimal.ZERO) > 0 && rowPendingPreview.compareTo(BigDecimal.ZERO) > 0) {
                    rowSettlementStatus = "PARTIALLY_SETTLED";
                } else {
                    rowSettlementStatus = "PENDING_SETTLEMENT";
                }
            }

            BigDecimal rowPending = isCodOrder
                    ? collectedCod.subtract(rowSettled).max(BigDecimal.ZERO)
                    : zero();

            if (!matchesSettlementFilter(filter.getCodSettlementStatus(), rowSettlementStatus, rowPending)) {
                continue;
            }

            // Build sanitized customer name (exclude PII like phone, email, address, documents, credentials)
            CustomerProfile cp = customerProfileByUserId.get(order.getCustomer().getId());
            String customerName = (cp != null && StringUtils.hasText(cp.getBusinessName()))
                    ? cp.getBusinessName().trim()
                    : order.getCustomer().getFullName();

            List<OrderItem> items = itemsByOrderId.getOrDefault(order.getId(), List.of());
            String productNames = items.isEmpty()
                    ? "Wholesale Produce Lot"
                    : items.stream()
                            .map(OrderItem::getProductNameSnapshot)
                            .filter(StringUtils::hasText)
                            .collect(Collectors.joining(", "));
            String quantitiesSummary = items.isEmpty()
                    ? formatQty(d.getTotalPackageWeightKg()) + " KG"
                    : items.stream()
                            .map(oi -> formatQty(oi.getQuantity()) + " " + oi.getUnit().name())
                            .collect(Collectors.joining(", "));

            Instant completionDate = d.getDeliveryStatus() == DeliveryStatus.DELIVERED
                    ? (d.getDeliveredAt() != null ? d.getDeliveredAt() : order.getDeliveredAt())
                    : null;

            matchedRows.add(DeliveryReportOrderItemDto.builder()
                    .deliveryId(d.getId())
                    .orderId(order.getId())
                    .orderNumber(order.getOrderNumber())
                    .trackingNumber(d.getTrackingNumber())
                    .orderDate(placedAt)
                    .customerName(customerName)
                    .productNames(productNames)
                    .quantitiesSummary(quantitiesSummary)
                    .totalWeightKg(d.getTotalPackageWeightKg() != null ? d.getTotalPackageWeightKg() : BigDecimal.ZERO)
                    .orderAmount(orderAmt)
                    .paymentMethod(pm.name())
                    .codOrder(isCodOrder)
                    .codExpectedAmount(codExpected)
                    .collectedCodAmount(collectedCod)
                    .settledAmount(rowSettled)
                    .pendingSettlementAmount(rowPending)
                    .codSettlementStatus(rowSettlementStatus)
                    .settlementReference(settlementRef)
                    .settlementDate(settlementDate)
                    .deliveryStatus(d.getDeliveryStatus().name())
                    .deliveryCompletionDate(completionDate)
                    .codCollectedAt(col != null ? col.getCollectedAt() : d.getCodCollectedAt())
                    .build());

            if (d.getDeliveryStatus() == DeliveryStatus.DELIVERED) {
                deliveredCount++;
            } else if (d.getDeliveryStatus() == DeliveryStatus.CANCELLED || order.getOrderStatus() == OrderStatus.CANCELLED) {
                cancelledCount++;
            } else {
                activeOrOtherCount++;
            }

            totalOrderValue = totalOrderValue.add(orderAmt);

            if (isCodOrder) {
                codOrderCount++;
                codOrderValue = codOrderValue.add(orderAmt);
                totalCodCollected = totalCodCollected.add(collectedCod);
                totalSettledAmount = totalSettledAmount.add(rowSettled);
                pendingSettlementAmount = pendingSettlementAmount.add(rowPending);
            } else if (pm == PaymentMethod.CREDIT || pm == PaymentMethod.BUSINESS_CREDIT) {
                creditOrderCount++;
                creditOrderValue = creditOrderValue.add(orderAmt);
            } else {
                // RAZORPAY_ONLINE, UPI, CARD, NET_BANKING, BANK_TRANSFER, etc. — isolated from cash totals
                onlinePaidOrderCount++;
                onlinePaidOrderValue = onlinePaidOrderValue.add(orderAmt);
            }
        }

        List<CodSettlement> allPartnerSettlements = codSettlementRepository
                .findByDeliveryPartnerIdOrderBySettlementDateDescCreatedAtDesc(partner.getId());
        List<DeliveryReportSettlementDto> settlementDtos = new ArrayList<>();
        for (CodSettlement s : allPartnerSettlements) {
            boolean inDateRange = (range.fromDate() == null || !s.getSettlementDate().isBefore(range.fromDate()))
                    && (range.toDate() == null || !s.getSettlementDate().isAfter(range.toDate()));
            boolean linkedToMatchedOrder = matchedSettlementIds.contains(s.getId());
            if (!inDateRange && !linkedToMatchedOrder) {
                continue;
            }
            if (filter.getCodSettlementStatus() == CodSettlementFilter.SETTLED && s.getStatus() != CodSettlementStatus.SETTLED) {
                continue;
            }
            if (filter.getCodSettlementStatus() == CodSettlementFilter.REVERSED && s.getStatus() != CodSettlementStatus.REVERSED) {
                continue;
            }
            settlementDtos.add(DeliveryReportSettlementDto.builder()
                    .settlementId(s.getId())
                    .settlementReference(s.getSettlementReference())
                    .settlementDate(s.getSettlementDate())
                    .settlementMethod(s.getSettlementMethod())
                    .settlementReferenceExternal(s.getSettlementReferenceExternal())
                    .totalCollectedAmount(scale2(s.getTotalCollectedAmount()))
                    .settledAmount(scale2(s.getSettledAmount()))
                    .status(s.getStatus().name())
                    .verifiedByName(s.getVerifiedBy() != null ? s.getVerifiedBy().getFullName() : "Admin")
                    .verifiedAt(s.getVerifiedAt())
                    .reversalReason(s.getReversalReason())
                    .notes(s.getNotes())
                    .orderNumbers(new ArrayList<>(orderNumbersBySettlementId.getOrDefault(s.getId(), Set.of())))
                    .build());
        }

        String reportId = erpNumberService.nextNumber("DRPT");
        DeliveryPartnerReportSummaryDto summary = DeliveryPartnerReportSummaryDto.builder()
                .totalOrders(matchedRows.size())
                .deliveredOrders(deliveredCount)
                .cancelledOrders(cancelledCount)
                .activeOrOtherOrders(activeOrOtherCount)
                .totalOrderValue(scale2(totalOrderValue))
                .onlinePaidOrderCount(onlinePaidOrderCount)
                .onlinePaidOrderValue(scale2(onlinePaidOrderValue))
                .creditOrderCount(creditOrderCount)
                .creditOrderValue(scale2(creditOrderValue))
                .codOrderCount(codOrderCount)
                .codOrderValue(scale2(codOrderValue))
                .totalCodCollected(scale2(totalCodCollected))
                .totalSettledAmount(scale2(totalSettledAmount))
                .pendingSettlementAmount(scale2(pendingSettlementAmount))
                .build();

        return DeliveryPartnerReportResponseDto.builder()
                .reportId(reportId)
                .businessName(BUSINESS_NAME)
                .brandTagline(BRAND_TAGLINE)
                .deliveryPartnerId(partner.getId())
                .deliveryPartnerCode(String.format("DP-%05d", partner.getId()))
                .deliveryPartnerName(partner.getUser().getFullName())
                .vehicleInfo(partner.getVehicleType() + " (" + partner.getVehicleNumber() + ")")
                .selectedDatePreset(range.preset().name())
                .selectedDateRangeLabel(range.label())
                .fromDate(range.fromDate())
                .toDate(range.toDate())
                .appliedFiltersSummary(buildFiltersSummary(filter))
                .generatedAt(Instant.now())
                .timezone(zone.getId())
                .summary(summary)
                .orders(matchedRows)
                .settlements(settlementDtos)
                .build();
    }

    private boolean matchesSettlementFilter(CodSettlementFilter filter, String rowStatus, BigDecimal pendingAmt) {
        if (filter == null || filter == CodSettlementFilter.ALL) {
            return true;
        }
        return switch (filter) {
            case SETTLED -> "SETTLED".equals(rowStatus);
            case PENDING_SETTLEMENT -> "PENDING_SETTLEMENT".equals(rowStatus)
                    || "PARTIALLY_SETTLED".equals(rowStatus)
                    || pendingAmt.compareTo(BigDecimal.ZERO) > 0;
            case PARTIALLY_SETTLED -> "PARTIALLY_SETTLED".equals(rowStatus);
            case UNCOLLECTED -> "UNCOLLECTED".equals(rowStatus);
            case REVERSED -> "REVERSED".equals(rowStatus);
            case NON_COD -> "NON_COD".equals(rowStatus);
            case ALL -> true;
        };
    }

    private String buildFiltersSummary(ReportFilter f) {
        List<String> parts = new ArrayList<>();
        parts.add("Status: " + (f.getDeliveryStatus() != null ? f.getDeliveryStatus().name() : "ALL"));
        parts.add("Payment: " + (f.getPaymentMethod() != null ? f.getPaymentMethod().name() : "ALL"));
        parts.add("COD Settlement: " + (f.getCodSettlementStatus() != null ? f.getCodSettlementStatus().name() : "ALL"));
        return String.join(" | ", parts);
    }

    private ResolvedRange resolveDateRange(DatePreset presetRaw, LocalDate customFrom, LocalDate customTo, ZoneId zone) {
        DatePreset preset = presetRaw != null ? presetRaw : DatePreset.ALL_TIME;
        LocalDate today = LocalDate.now(zone);
        return switch (preset) {
            case TODAY -> new ResolvedRange(preset, today, today, "Today (" + today + ")");
            case YESTERDAY -> {
                LocalDate y = today.minusDays(1);
                yield new ResolvedRange(preset, y, y, "Yesterday (" + y + ")");
            }
            case THIS_WEEK -> {
                LocalDate start = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
                yield new ResolvedRange(preset, start, today, "This Week (" + start + " to " + today + ")");
            }
            case THIS_MONTH -> {
                LocalDate start = today.withDayOfMonth(1);
                yield new ResolvedRange(preset, start, today, "This Month (" + start + " to " + today + ")");
            }
            case LAST_MONTH -> {
                LocalDate prevMonth = today.minusMonths(1);
                LocalDate start = prevMonth.withDayOfMonth(1);
                LocalDate end = prevMonth.withDayOfMonth(prevMonth.lengthOfMonth());
                yield new ResolvedRange(preset, start, end, "Last Month (" + start + " to " + end + ")");
            }
            case CUSTOM -> {
                if (customFrom != null && customTo != null && customFrom.isAfter(customTo)) {
                    throw new BadRequestException("Custom start date must not be after end date.");
                }
                if (customFrom == null && customTo == null) {
                    throw new BadRequestException("Please select at least a start date or end date for Custom Date Range.");
                }
                String label = "Custom (" + (customFrom != null ? customFrom : "Start") + " to " + (customTo != null ? customTo : "Present") + ")";
                yield new ResolvedRange(preset, customFrom, customTo, label);
            }
            case ALL_TIME -> new ResolvedRange(preset, null, null, "All Time (Complete History)");
        };
    }

    private ZoneId resolveZone() {
        try {
            return Objects.requireNonNullElse(businessSettingsService.getConfiguredZone(), ZoneId.of("Asia/Kolkata"));
        } catch (Exception ex) {
            return ZoneId.of("Asia/Kolkata");
        }
    }

    private BigDecimal zero() {
        return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }

    private BigDecimal scale2(BigDecimal val) {
        return val != null ? val.setScale(2, RoundingMode.HALF_UP) : zero();
    }

    private String formatQty(BigDecimal qty) {
        if (qty == null) return "0";
        return qty.stripTrailingZeros().toPlainString();
    }

    private record ResolvedRange(DatePreset preset, LocalDate fromDate, LocalDate toDate, String label) {}
}
