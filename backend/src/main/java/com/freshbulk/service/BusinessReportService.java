package com.freshbulk.service;

import com.freshbulk.dto.common.PagedResponse;
import com.freshbulk.dto.erp.BusinessReportDtos;
import com.freshbulk.entity.ErpAuditLog;
import com.freshbulk.entity.InventoryBatch;
import com.freshbulk.entity.Order;
import com.freshbulk.entity.PurchaseOrder;
import com.freshbulk.entity.QuotationRequest;
import com.freshbulk.enums.BatchStatus;
import com.freshbulk.enums.CustomerReturnStatus;
import com.freshbulk.enums.ExpenseApprovalStatus;
import com.freshbulk.enums.PaymentPartyType;
import com.freshbulk.enums.PurchaseStatus;
import com.freshbulk.enums.QuotationStatus;
import com.freshbulk.repository.BusinessExpenseRepository;
import com.freshbulk.repository.BusinessPaymentRepository;
import com.freshbulk.repository.CustomerReturnRepository;
import com.freshbulk.repository.ErpAuditLogRepository;
import com.freshbulk.repository.InventoryBatchRepository;
import com.freshbulk.repository.OrderRepository;
import com.freshbulk.repository.PurchaseOrderRepository;
import com.freshbulk.repository.QuotationRequestRepository;
import com.freshbulk.repository.WastageRecordRepository;
import com.freshbulk.util.CsvSanitizer;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class BusinessReportService {

    private final ProfitCalculationService profitCalculationService;
    private final BusinessPaymentService businessPaymentService;
    private final BusinessSettingsService settingsService;
    private final OrderRepository orderRepository;
    private final PurchaseOrderRepository purchaseOrderRepository;
    private final BusinessPaymentRepository businessPaymentRepository;
    private final BusinessExpenseRepository expenseRepository;
    private final InventoryBatchRepository batchRepository;
    private final QuotationRequestRepository quotationRepository;
    private final CustomerReturnRepository customerReturnRepository;
    private final WastageRecordRepository wastageRecordRepository;
    private final ErpAuditLogRepository erpAuditLogRepository;
    private final ErpAuditService erpAuditService;

    @Transactional(readOnly = true)
    public BusinessReportDtos.BusinessDashboardDto getBusinessDashboard(LocalDate fromDate, LocalDate toDate) {
        ZoneId zone = settingsService.getConfiguredZone();
        LocalDate end = toDate != null ? toDate : LocalDate.now(zone);
        LocalDate start = fromDate != null ? fromDate : end;

        BusinessReportDtos.ProfitLossReportDto pl = profitCalculationService.calculateProfitAndLoss(start, end);
        BigDecimal collectedCustomer = nonNull(businessPaymentRepository.sumConfirmedPaymentsBetween(
                PaymentPartyType.CUSTOMER, start, end));
        List<PurchaseOrder> pos = purchaseOrderRepository.findByPurchaseDateBetweenOrderByPurchaseDateAsc(start, end);
        BigDecimal purchasesTotal = pos.stream()
                .filter(p -> p.getPurchaseStatus() != PurchaseStatus.CANCELLED && p.getPurchaseStatus() != PurchaseStatus.REJECTED)
                .map(PurchaseOrder::getGrandTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2, RoundingMode.HALF_UP);

        Instant startInstant = start.atStartOfDay(zone).toInstant();
        Instant endInstant = end.plusDays(1).atStartOfDay(zone).minusNanos(1).toInstant();
        long ordersCount = orderRepository.findByPlacedAtBetweenOrderByPlacedAtDesc(startInstant, endInstant).size();

        BigDecimal inventoryValue = BigDecimal.ZERO;
        for (InventoryBatch b : batchRepository.findAll()) {
            if (b.getBatchStatus() == BatchStatus.AVAILABLE && b.getAvailableQuantity().compareTo(BigDecimal.ZERO) > 0) {
                BigDecimal uc = b.getLandedUnitCost() != null && b.getLandedUnitCost().compareTo(BigDecimal.ZERO) > 0
                        ? b.getLandedUnitCost() : b.getPurchasePrice();
                inventoryValue = inventoryValue.add(b.getAvailableQuantity().multiply(uc));
            }
        }

        long pendingPOs = purchaseOrderRepository.countByPurchaseStatusIn(
                List.of(PurchaseStatus.PENDING_APPROVAL, PurchaseStatus.APPROVED, PurchaseStatus.SENT_TO_SUPPLIER));
        long pendingQuotes = quotationRepository.countByStatusIn(
                List.of(QuotationStatus.REQUESTED, QuotationStatus.UNDER_REVIEW, QuotationStatus.REVISION_REQUESTED));
        long pendingReturns = customerReturnRepository.countByStatusIn(
                List.of(CustomerReturnStatus.REQUESTED, CustomerReturnStatus.UNDER_REVIEW, CustomerReturnStatus.APPROVED));

        BigDecimal overdueAmount = BigDecimal.ZERO;
        var aging = businessPaymentService.generateAgingReport(PaymentPartyType.CUSTOMER);
        overdueAmount = aging.getDays1To15().add(aging.getDays16To30()).add(aging.getDays31To60()).add(aging.getOver60Days())
                .setScale(2, RoundingMode.HALF_UP);

        List<BusinessReportDtos.DailyTrendPointDto> trends = buildDailyTrendSeries(start, end, zone);

        return BusinessReportDtos.BusinessDashboardDto.builder()
                .fromDate(start)
                .toDate(end)
                .timezone(zone.getId())
                .ordersCount(ordersCount)
                .placedOrderValue(pl.getPlacedOrderValue())
                .recognizedSales(pl.getNetSales())
                .purchasesTotal(purchasesTotal)
                .collectedCustomerPayments(collectedCustomer.setScale(2, RoundingMode.HALF_UP))
                .operatingExpenses(pl.getOperatingExpenses())
                .cogs(pl.getCostOfGoodsSold())
                .grossProfit(pl.getGrossProfit())
                .operatingProfit(pl.getOperatingProfit())
                .outstandingCustomerCredit(pl.getOutstandingReceivables())
                .outstandingSupplierPayables(pl.getOutstandingSupplierPayables())
                .availableInventoryValue(inventoryValue.setScale(2, RoundingMode.HALF_UP))
                .pendingPurchaseOrders(pendingPOs)
                .pendingQuotations(pendingQuotes)
                .pendingReturnRequests(pendingReturns)
                .stockWastageValue(pl.getRecognizedWastageLoss())
                .overduePaymentsAmount(overdueAmount)
                .trends(trends)
                .expenseDistribution(pl.getExpenseCategories())
                .topProfitableVegetables(pl.getProductProfitability().stream().limit(8).toList())
                .build();
    }

    @Transactional(readOnly = true)
    public BusinessReportDtos.ProfitLossReportDto getProfitAndLossReport(LocalDate fromDate, LocalDate toDate) {
        ZoneId zone = settingsService.getConfiguredZone();
        LocalDate end = toDate != null ? toDate : LocalDate.now(zone);
        LocalDate start = fromDate != null ? fromDate : end.minusDays(29);
        BusinessReportDtos.ProfitLossReportDto report = profitCalculationService.calculateProfitAndLoss(start, end);
        BigDecimal collected = nonNull(businessPaymentRepository.sumConfirmedPaymentsBetween(PaymentPartyType.CUSTOMER, start, end));
        report.setCollectedPayments(collected.setScale(2, RoundingMode.HALF_UP));
        return report;
    }

    @Transactional(readOnly = true)
    public List<BusinessReportDtos.StockValuationRowDto> getStockValuationReport() {
        Map<Long, StockAcc> accMap = new LinkedHashMap<>();
        for (InventoryBatch b : batchRepository.findAll()) {
            if (b.getBatchStatus() != BatchStatus.AVAILABLE || b.getAvailableQuantity().compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }
            Long pid = b.getProduct().getId();
            StockAcc acc = accMap.computeIfAbsent(pid, k -> new StockAcc(
                    pid,
                    b.getProduct().getName(),
                    b.getProduct().getSku(),
                    b.getProduct().getCategory() != null ? b.getProduct().getCategory().getName() : "General"
            ));
            BigDecimal uc = b.getLandedUnitCost() != null && b.getLandedUnitCost().compareTo(BigDecimal.ZERO) > 0
                    ? b.getLandedUnitCost() : b.getPurchasePrice();
            acc.avail = acc.avail.add(b.getAvailableQuantity());
            acc.reserved = acc.reserved.add(b.getReservedQuantity());
            acc.value = acc.value.add(b.getAvailableQuantity().multiply(uc));
        }

        List<BusinessReportDtos.StockValuationRowDto> rows = new ArrayList<>();
        for (StockAcc a : accMap.values()) {
            BigDecimal avgCost = a.avail.compareTo(BigDecimal.ZERO) > 0
                    ? a.value.divide(a.avail, 2, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            rows.add(BusinessReportDtos.StockValuationRowDto.builder()
                    .productId(a.productId)
                    .productName(a.name)
                    .sku(a.sku)
                    .categoryName(a.category)
                    .availableQuantity(a.avail.setScale(3, RoundingMode.HALF_UP))
                    .reservedQuantity(a.reserved.setScale(3, RoundingMode.HALF_UP))
                    .weightedLandedUnitCost(avgCost)
                    .totalValuation(a.value.setScale(2, RoundingMode.HALF_UP))
                    .build());
        }
        rows.sort((x, y) -> y.getTotalValuation().compareTo(x.getTotalValuation()));
        return rows;
    }

    @Transactional(readOnly = true)
    public BusinessReportDtos.QuotationConversionSummaryDto getQuotationConversionSummary() {
        List<QuotationRequest> all = quotationRepository.findAll();
        long total = all.size();
        long quoted = all.stream().filter(q -> q.getStatus() == QuotationStatus.QUOTED).count();
        long accepted = all.stream().filter(q -> q.getStatus() == QuotationStatus.ACCEPTED).count();
        long converted = all.stream().filter(q -> q.getStatus() == QuotationStatus.CONVERTED_TO_ORDER).count();
        long rejOrExp = all.stream().filter(q -> q.getStatus() == QuotationStatus.REJECTED || q.getStatus() == QuotationStatus.EXPIRED).count();
        BigDecimal convertedTotal = all.stream()
                .filter(q -> q.getStatus() == QuotationStatus.CONVERTED_TO_ORDER)
                .map(QuotationRequest::getGrandTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2, RoundingMode.HALF_UP);
        BigDecimal rate = total > 0
                ? BigDecimal.valueOf(converted * 100.0 / total).setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        return BusinessReportDtos.QuotationConversionSummaryDto.builder()
                .totalQuotations(total)
                .quotedCount(quoted)
                .acceptedCount(accepted)
                .convertedCount(converted)
                .rejectedOrExpiredCount(rejOrExp)
                .conversionRatePercent(rate)
                .convertedOrderTotal(convertedTotal)
                .build();
    }

    @Transactional
    public String exportProfitAndLossCsv(LocalDate fromDate, LocalDate toDate, Long actorId, HttpServletRequest request) {
        BusinessReportDtos.ProfitLossReportDto pl = getProfitAndLossReport(fromDate, toDate);
        erpAuditService.record(
                actorId, "ADMIN", "FINANCIAL_REPORT_EXPORTED", "PROFIT_LOSS_REPORT", null,
                null, Map.of("fromDate", String.valueOf(pl.getFromDate()), "toDate", String.valueOf(pl.getToDate())),
                "Exported Profit & Loss CSV", request
        );

        StringBuilder sb = new StringBuilder();
        sb.append("Metric,Amount,Currency\n")
          .append("FromDate,").append(CsvSanitizer.escapeCsvCell(pl.getFromDate())).append(",-\n")
          .append("ToDate,").append(CsvSanitizer.escapeCsvCell(pl.getToDate())).append(",-\n")
          .append("PlacedOrderValue,").append(CsvSanitizer.escapeCsvCell(pl.getPlacedOrderValue())).append(",INR\n")
          .append("RecognizedGrossSales,").append(CsvSanitizer.escapeCsvCell(pl.getRecognizedGrossSales())).append(",INR\n")
          .append("Discounts,").append(CsvSanitizer.escapeCsvCell(pl.getSalesDiscounts())).append(",INR\n")
          .append("ReturnCredits,").append(CsvSanitizer.escapeCsvCell(pl.getCustomerReturnCredits())).append(",INR\n")
          .append("NetSales,").append(CsvSanitizer.escapeCsvCell(pl.getNetSales())).append(",INR\n")
          .append("CostOfGoodsSold,").append(CsvSanitizer.escapeCsvCell(pl.getCostOfGoodsSold())).append(",INR\n")
          .append("GrossProfit,").append(CsvSanitizer.escapeCsvCell(pl.getGrossProfit())).append(",INR\n")
          .append("OperatingExpenses,").append(CsvSanitizer.escapeCsvCell(pl.getOperatingExpenses())).append(",INR\n")
          .append("RecognizedWastageLoss,").append(CsvSanitizer.escapeCsvCell(pl.getRecognizedWastageLoss())).append(",INR\n")
          .append("OperatingProfit,").append(CsvSanitizer.escapeCsvCell(pl.getOperatingProfit())).append(",INR\n")
          .append("CollectedPayments,").append(CsvSanitizer.escapeCsvCell(pl.getCollectedPayments())).append(",INR\n")
          .append("OutstandingReceivables,").append(CsvSanitizer.escapeCsvCell(pl.getOutstandingReceivables())).append(",INR\n")
          .append("OutstandingSupplierPayables,").append(CsvSanitizer.escapeCsvCell(pl.getOutstandingSupplierPayables())).append(",INR\n");
        return sb.toString();
    }

    @Transactional(readOnly = true)
    public PagedResponse<BusinessReportDtos.ErpAuditLogDto> getErpAuditLogs(int page, int size) {
        var pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100));
        Page<ErpAuditLog> logs = erpAuditLogRepository.findAllByOrderByCreatedAtDesc(pageable);
        List<BusinessReportDtos.ErpAuditLogDto> dtos = logs.getContent().stream()
                .map(l -> BusinessReportDtos.ErpAuditLogDto.builder()
                        .id(l.getId())
                        .actorName(l.getActorUser() != null ? l.getActorUser().getFullName() : "System")
                        .actorRole(l.getActorRole())
                        .action(l.getAction())
                        .resourceType(l.getResourceType())
                        .resourceId(l.getResourceId())
                        .previousValue(l.getPreviousValue())
                        .newValue(l.getNewValue())
                        .reason(l.getReason())
                        .ipAddress(l.getIpAddress())
                        .createdAt(l.getCreatedAt())
                        .build())
                .toList();
        return PagedResponse.fromPage(new PageImpl<>(dtos, pageable, logs.getTotalElements()));
    }

    private List<BusinessReportDtos.DailyTrendPointDto> buildDailyTrendSeries(LocalDate start, LocalDate end, ZoneId zone) {
        List<BusinessReportDtos.DailyTrendPointDto> points = new ArrayList<>();
        LocalDate cursor = start;
        // Cap chart window at 31 daily points cleanly if large custom range
        if (java.time.temporal.ChronoUnit.DAYS.between(start, end) > 31) {
            cursor = end.minusDays(30);
        }
        while (!cursor.isAfter(end)) {
            Instant dStart = cursor.atStartOfDay(zone).toInstant();
            Instant dEnd = cursor.plusDays(1).atStartOfDay(zone).minusNanos(1).toInstant();
            BigDecimal daySales = orderRepository.findByPlacedAtBetweenOrderByPlacedAtDesc(dStart, dEnd).stream()
                    .filter(o -> o.getOrderStatus() == com.freshbulk.enums.OrderStatus.DELIVERED)
                    .map(Order::getTotalAmount).reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2, RoundingMode.HALF_UP);
            BigDecimal dayPurchases = purchaseOrderRepository.findByPurchaseDateBetweenOrderByPurchaseDateAsc(cursor, cursor).stream()
                    .filter(p -> p.getPurchaseStatus() != PurchaseStatus.CANCELLED && p.getPurchaseStatus() != PurchaseStatus.REJECTED)
                    .map(PurchaseOrder::getGrandTotal).reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2, RoundingMode.HALF_UP);
            BigDecimal dayCollected = nonNull(businessPaymentRepository.sumConfirmedPaymentsBetween(PaymentPartyType.CUSTOMER, cursor, cursor));
            BigDecimal dayExpenses = nonNull(expenseRepository.sumPostedExpensesBetween(
                    List.of(ExpenseApprovalStatus.APPROVED, ExpenseApprovalStatus.RECORDED), cursor, cursor));
            BigDecimal dayWastage = nonNull(wastageRecordRepository.sumEstimatedCostImpact(null, cursor, cursor));
            BigDecimal dayCogs = orderRepository.findByPlacedAtBetweenOrderByPlacedAtDesc(dStart, dEnd).stream()
                    .filter(o -> o.getOrderStatus() == com.freshbulk.enums.OrderStatus.DELIVERED)
                    .map(o -> nonNull(o.getCogsAmount())).reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2, RoundingMode.HALF_UP);

            points.add(BusinessReportDtos.DailyTrendPointDto.builder()
                    .date(cursor)
                    .label(cursor.toString())
                    .sales(daySales)
                    .purchases(dayPurchases)
                    .cogs(dayCogs)
                    .grossProfit(daySales.subtract(dayCogs).setScale(2, RoundingMode.HALF_UP))
                    .collectedPayments(dayCollected.setScale(2, RoundingMode.HALF_UP))
                    .expenses(dayExpenses.setScale(2, RoundingMode.HALF_UP))
                    .wastageLoss(dayWastage.setScale(2, RoundingMode.HALF_UP))
                    .build());
            cursor = cursor.plusDays(1);
        }
        return points;
    }

    private BigDecimal nonNull(BigDecimal v) {
        return v != null ? v : BigDecimal.ZERO;
    }

    private static class StockAcc {
        final Long productId;
        final String name;
        final String sku;
        final String category;
        BigDecimal avail = BigDecimal.ZERO;
        BigDecimal reserved = BigDecimal.ZERO;
        BigDecimal value = BigDecimal.ZERO;

        StockAcc(Long productId, String name, String sku, String category) {
            this.productId = productId;
            this.name = name;
            this.sku = sku;
            this.category = category;
        }
    }
}
