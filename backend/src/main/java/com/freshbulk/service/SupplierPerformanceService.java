package com.freshbulk.service;

import com.freshbulk.dto.erp.PurchaseDtos;
import com.freshbulk.entity.GoodsReceipt;
import com.freshbulk.entity.PurchaseOrder;
import com.freshbulk.entity.PurchaseOrderItem;
import com.freshbulk.entity.SupplierLedgerEntry;
import com.freshbulk.entity.SupplierProfile;
import com.freshbulk.enums.PurchaseStatus;
import com.freshbulk.exception.ResourceNotFoundException;
import com.freshbulk.repository.GoodsReceiptRepository;
import com.freshbulk.repository.PurchaseOrderItemRepository;
import com.freshbulk.repository.PurchaseOrderRepository;
import com.freshbulk.repository.SupplierLedgerEntryRepository;
import com.freshbulk.repository.SupplierProfileRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Calculates live supplier procurement and delivery performance strictly from persisted database records.
 *
 * Formulas:
 * - On-time delivery % = (receipts with receivedDate <= expectedDeliveryDate / receipts with expectedDeliveryDate) * 100
 * - Rejection % = (totalRejected + totalDamaged) / (totalAccepted + totalRejected + totalDamaged) * 100
 * - Average procurement cost = totalAcceptedPurchaseValue / totalAcceptedQuantity
 */
@Service
@RequiredArgsConstructor
public class SupplierPerformanceService {

    private final SupplierProfileRepository supplierProfileRepository;
    private final PurchaseOrderRepository purchaseOrderRepository;
    private final PurchaseOrderItemRepository poItemRepository;
    private final GoodsReceiptRepository goodsReceiptRepository;
    private final SupplierLedgerEntryRepository supplierLedgerRepository;

    @Transactional(readOnly = true)
    public PurchaseDtos.SupplierPerformanceDto calculateSupplierPerformance(Long supplierId) {
        SupplierProfile supplier = supplierProfileRepository.findById(supplierId)
                .orElseThrow(() -> new ResourceNotFoundException("Supplier not found: " + supplierId));

        List<PurchaseOrder> pos = purchaseOrderRepository.findBySupplierIdOrderByPurchaseDateDesc(supplierId);
        List<GoodsReceipt> grns = goodsReceiptRepository.findBySupplierIdOrderByReceivedDateDesc(supplierId);
        List<SupplierLedgerEntry> ledger = supplierLedgerRepository.findBySupplierIdOrderByTransactionDateAscIdAsc(supplierId);

        long totalOrders = pos.size();
        long completedOrders = pos.stream()
                .filter(p -> p.getPurchaseStatus() == PurchaseStatus.RECEIVED || p.getPurchaseStatus() == PurchaseStatus.COMPLETED)
                .count();

        BigDecimal totalOrderedQty = BigDecimal.ZERO;
        for (PurchaseOrder po : pos) {
            if (po.getPurchaseStatus() != PurchaseStatus.CANCELLED && po.getPurchaseStatus() != PurchaseStatus.REJECTED) {
                for (PurchaseOrderItem item : poItemRepository.findByPurchaseOrderIdOrderByIdAsc(po.getId())) {
                    totalOrderedQty = totalOrderedQty.add(item.getOrderedQuantity());
                }
            }
        }

        BigDecimal totalAccepted = BigDecimal.ZERO;
        BigDecimal totalRejected = BigDecimal.ZERO;
        BigDecimal totalAcceptedValue = BigDecimal.ZERO;
        long totalGrnsWithExpected = 0;
        long onTimeGrns = 0;

        for (GoodsReceipt grn : grns) {
            totalAccepted = totalAccepted.add(grn.getTotalAcceptedQuantity());
            totalRejected = totalRejected.add(grn.getTotalRejectedQuantity()).add(grn.getTotalDamagedQuantity());
            totalAcceptedValue = totalAcceptedValue.add(grn.getAcceptedGoodsValue());
            LocalDate expected = grn.getPurchaseOrder().getExpectedDeliveryDate();
            if (expected != null) {
                totalGrnsWithExpected++;
                if (!grn.getReceivedDate().isAfter(expected)) {
                    onTimeGrns++;
                }
            }
        }

        BigDecimal onTimePct = totalGrnsWithExpected > 0
                ? BigDecimal.valueOf(onTimeGrns * 100.0 / totalGrnsWithExpected).setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        BigDecimal totalInspected = totalAccepted.add(totalRejected);
        BigDecimal rejectionPct = totalInspected.compareTo(BigDecimal.ZERO) > 0
                ? totalRejected.multiply(BigDecimal.valueOf(100)).divide(totalInspected, 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        BigDecimal avgCost = totalAccepted.compareTo(BigDecimal.ZERO) > 0
                ? totalAcceptedValue.divide(totalAccepted, 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        BigDecimal totalPaid = ledger.stream()
                .map(SupplierLedgerEntry::getPaymentAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal outstanding = supplierLedgerRepository.calculateOutstandingPayable(supplierId);

        return PurchaseDtos.SupplierPerformanceDto.builder()
                .supplierId(supplierId)
                .supplierName(supplier.getSupplierName())
                .totalPurchaseOrders(totalOrders)
                .completedPurchaseOrders(completedOrders)
                .totalOrderedQuantity(totalOrderedQty.setScale(3, RoundingMode.HALF_UP))
                .totalAcceptedQuantity(totalAccepted.setScale(3, RoundingMode.HALF_UP))
                .totalRejectedQuantity(totalRejected.setScale(3, RoundingMode.HALF_UP))
                .onTimeDeliveryPercentage(onTimePct)
                .rejectionPercentage(rejectionPct)
                .averageProcurementCost(avgCost)
                .totalAcceptedPurchaseValue(totalAcceptedValue.setScale(2, RoundingMode.HALF_UP))
                .totalPaidAmount(totalPaid)
                .outstandingPayable(outstanding != null ? outstanding.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(2))
                .build();
    }

    @Transactional(readOnly = true)
    public PurchaseDtos.PurchaseReportDto generatePurchaseReport(LocalDate fromDate, LocalDate toDate) {
        LocalDate end = toDate != null ? toDate : LocalDate.now();
        LocalDate start = fromDate != null ? fromDate : end.minusDays(30);

        List<PurchaseOrder> orders = purchaseOrderRepository.findByPurchaseDateBetweenOrderByPurchaseDateAsc(start, end);
        BigDecimal totalOrderVal = BigDecimal.ZERO;
        BigDecimal totalCharges = BigDecimal.ZERO;
        long approvedOrCompleted = 0;
        for (PurchaseOrder po : orders) {
            if (po.getPurchaseStatus() != PurchaseStatus.CANCELLED && po.getPurchaseStatus() != PurchaseStatus.REJECTED) {
                totalOrderVal = totalOrderVal.add(po.getGrandTotal());
                totalCharges = totalCharges.add(po.getTotalProcurementCharges());
            }
            if (po.getPurchaseStatus() == PurchaseStatus.APPROVED
                    || po.getPurchaseStatus() == PurchaseStatus.SENT_TO_SUPPLIER
                    || po.getPurchaseStatus() == PurchaseStatus.PARTIALLY_RECEIVED
                    || po.getPurchaseStatus() == PurchaseStatus.RECEIVED
                    || po.getPurchaseStatus() == PurchaseStatus.COMPLETED) {
                approvedOrCompleted++;
            }
        }

        List<SupplierProfile> suppliers = supplierProfileRepository.findAll();
        List<PurchaseDtos.SupplierPerformanceDto> breakdown = new ArrayList<>();
        BigDecimal totalLanded = BigDecimal.ZERO;
        for (SupplierProfile sp : suppliers) {
            PurchaseDtos.SupplierPerformanceDto perf = calculateSupplierPerformance(sp.getId());
            if (perf.getTotalPurchaseOrders() > 0) {
                breakdown.add(perf);
                totalLanded = totalLanded.add(perf.getTotalAcceptedPurchaseValue());
            }
        }

        return PurchaseDtos.PurchaseReportDto.builder()
                .fromDate(start)
                .toDate(end)
                .totalPurchaseOrders(orders.size())
                .approvedOrCompletedOrders(approvedOrCompleted)
                .totalOrderValue(totalOrderVal.setScale(2, RoundingMode.HALF_UP))
                .totalProcurementCharges(totalCharges.setScale(2, RoundingMode.HALF_UP))
                .totalAcceptedLandedValue(totalLanded.setScale(2, RoundingMode.HALF_UP))
                .supplierBreakdown(breakdown)
                .build();
    }
}
