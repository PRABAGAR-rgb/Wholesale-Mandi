package com.freshbulk.service;

import com.freshbulk.dto.erp.FinanceDtos;
import com.freshbulk.entity.BusinessPayment;
import com.freshbulk.entity.GoodsReceipt;
import com.freshbulk.entity.PurchaseOrder;
import com.freshbulk.entity.SupplierLedgerEntry;
import com.freshbulk.entity.SupplierProfile;
import com.freshbulk.entity.User;
import com.freshbulk.enums.SupplierLedgerEntryType;
import com.freshbulk.exception.BadRequestException;
import com.freshbulk.exception.ResourceNotFoundException;
import com.freshbulk.repository.SupplierLedgerEntryRepository;
import com.freshbulk.repository.SupplierProfileRepository;
import com.freshbulk.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Append-only supplier accounts payable ledger.
 * Payables are recognized upon authorized Goods Receipt acceptance (never upon PO creation).
 */
@Service
@RequiredArgsConstructor
public class SupplierLedgerService {

    private final SupplierLedgerEntryRepository ledgerRepository;
    private final SupplierProfileRepository supplierProfileRepository;
    private final UserRepository userRepository;
    private final ErpNumberService numberService;
    private final ErpAuditService erpAuditService;
    private final BusinessSettingsService settingsService;

    @Transactional
    public SupplierLedgerEntry postEntry(
            SupplierProfile supplier,
            SupplierLedgerEntryType entryType,
            BigDecimal payableAmount,
            BigDecimal paymentAmount,
            BigDecimal adjustmentAmount,
            LocalDate transactionDate,
            LocalDate dueDate,
            PurchaseOrder po,
            GoodsReceipt grn,
            BusinessPayment payment,
            SupplierLedgerEntry reversedEntry,
            String invoiceRef,
            String notes,
            User actor
    ) {
        BigDecimal pay = payableAmount != null ? payableAmount.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(2);
        BigDecimal paid = paymentAmount != null ? paymentAmount.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(2);
        BigDecimal adj = adjustmentAmount != null ? adjustmentAmount.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(2);

        LocalDate txDate = transactionDate != null ? transactionDate : LocalDate.now(settingsService.getConfiguredZone());
        SupplierLedgerEntry entry = new SupplierLedgerEntry();
        entry.setSupplier(supplier);
        entry.setEntryReference(numberService.nextNumber("SL"));
        entry.setPurchaseOrder(po);
        entry.setGoodsReceipt(grn);
        entry.setSupplierInvoiceReference(invoiceRef);
        entry.setTransactionDate(txDate);
        entry.setEntryType(entryType);
        entry.setPayableAmount(pay);
        entry.setPaymentAmount(paid);
        entry.setAdjustmentAmount(adj);
        entry.setDueDate(dueDate);
        entry.setBusinessPayment(payment);
        entry.setReversedEntry(reversedEntry);
        entry.setNotes(notes);
        entry.setCreatedBy(actor);
        return ledgerRepository.save(entry);
    }

    @Transactional
    public SupplierLedgerEntry postAcceptedGoodsPayable(GoodsReceipt grn, User actor) {
        if (ledgerRepository.existsByGoodsReceiptIdAndEntryType(grn.getId(), SupplierLedgerEntryType.ACCEPTED_PURCHASE)) {
            return null; // duplicate payable recognition guard
        }
        if (grn.getAcceptedGoodsValue().compareTo(BigDecimal.ZERO) <= 0) {
            return null;
        }
        LocalDate dueDate = grn.getReceivedDate().plusDays(15);
        return postEntry(
                grn.getSupplier(),
                SupplierLedgerEntryType.ACCEPTED_PURCHASE,
                grn.getAcceptedGoodsValue(),
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                grn.getReceivedDate(),
                dueDate,
                grn.getPurchaseOrder(),
                grn,
                null,
                null,
                null,
                "Accepted goods receipt " + grn.getGrnNumber() + " against PO " + grn.getPurchaseOrder().getPoNumber(),
                actor
        );
    }

    @Transactional
    public SupplierLedgerEntry postSupplierPayment(BusinessPayment payment, User actor) {
        if (ledgerRepository.existsByBusinessPaymentIdAndEntryType(payment.getId(), SupplierLedgerEntryType.SUPPLIER_PAYMENT)) {
            return null;
        }
        return postEntry(
                payment.getSupplier(),
                SupplierLedgerEntryType.SUPPLIER_PAYMENT,
                BigDecimal.ZERO,
                payment.getAmount(),
                BigDecimal.ZERO,
                payment.getPaymentDate(),
                null,
                null,
                null,
                payment,
                null,
                payment.getExternalReference(),
                "Supplier payment " + payment.getPaymentReference() + " (" + payment.getPaymentMethod().name() + ")",
                actor
        );
    }

    @Transactional
    public SupplierLedgerEntry postPurchaseReturnCredit(
            SupplierProfile supplier,
            PurchaseOrder po,
            GoodsReceipt grn,
            BigDecimal creditAmount,
            String returnNumber,
            String reason,
            User actor
    ) {
        return postEntry(
                supplier,
                SupplierLedgerEntryType.PURCHASE_RETURN,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                creditAmount,
                LocalDate.now(settingsService.getConfiguredZone()),
                null,
                po,
                grn,
                null,
                null,
                returnNumber,
                "Purchase return credit " + returnNumber + ": " + reason,
                actor
        );
    }

    @Transactional
    public FinanceDtos.SupplierLedgerEntryDto recordAdjustment(
            Long supplierId,
            FinanceDtos.SupplierLedgerAdjustmentRequest req,
            Long actorUserId,
            HttpServletRequest httpRequest
    ) {
        SupplierProfile supplier = supplierProfileRepository.findById(supplierId)
                .orElseThrow(() -> new ResourceNotFoundException("Supplier not found: " + supplierId));
        User actor = userRepository.findById(actorUserId).orElse(null);
        if (req.getEntryType() != SupplierLedgerEntryType.ADJUSTMENT) {
            throw new BadRequestException("Direct supplier entry supports ADJUSTMENT only");
        }
        SupplierLedgerEntry saved = postEntry(
                supplier,
                SupplierLedgerEntryType.ADJUSTMENT,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                req.getAmount(),
                req.getTransactionDate(),
                req.getDueDate(),
                null,
                null,
                null,
                null,
                req.getSupplierInvoiceReference(),
                req.getNotes().trim(),
                actor
        );
        erpAuditService.record(
                actorUserId,
                "ADMIN",
                "SUPPLIER_LEDGER_ADJUSTMENT",
                "SUPPLIER_LEDGER",
                saved.getId(),
                null,
                Map.of("entryRef", saved.getEntryReference(), "adjustmentAmount", req.getAmount()),
                req.getNotes(),
                httpRequest
        );
        return toDto(saved);
    }

    @Transactional
    public FinanceDtos.SupplierLedgerEntryDto reverseEntry(
            Long entryId,
            String reason,
            Long actorUserId,
            HttpServletRequest httpRequest
    ) {
        SupplierLedgerEntry original = ledgerRepository.findById(entryId)
                .orElseThrow(() -> new ResourceNotFoundException("Supplier ledger entry not found: " + entryId));
        if (original.getEntryType() == SupplierLedgerEntryType.REVERSAL) {
            throw new BadRequestException("Cannot reverse a reversal entry");
        }
        if (ledgerRepository.existsByReversedEntryId(original.getId())) {
            throw new BadRequestException("Supplier ledger entry " + original.getEntryReference() + " is already reversed");
        }
        User actor = userRepository.findById(actorUserId).orElse(null);
        // Flip signs via payment/payable counter-amounts
        SupplierLedgerEntry reversal = postEntry(
                original.getSupplier(),
                SupplierLedgerEntryType.REVERSAL,
                original.getPaymentAmount().add(original.getAdjustmentAmount()),
                original.getPayableAmount(),
                BigDecimal.ZERO,
                LocalDate.now(settingsService.getConfiguredZone()),
                null,
                original.getPurchaseOrder(),
                original.getGoodsReceipt(),
                original.getBusinessPayment(),
                original,
                original.getSupplierInvoiceReference(),
                "Reversal of " + original.getEntryReference() + ": " + reason.trim(),
                actor
        );

        erpAuditService.record(
                actorUserId,
                "ADMIN",
                "SUPPLIER_LEDGER_REVERSAL",
                "SUPPLIER_LEDGER",
                reversal.getId(),
                Map.of("reversedEntry", original.getEntryReference()),
                Map.of("reversalEntry", reversal.getEntryReference()),
                reason,
                httpRequest
        );
        return toDto(reversal);
    }

    @Transactional(readOnly = true)
    public BigDecimal getOutstandingPayable(Long supplierId) {
        BigDecimal bal = ledgerRepository.calculateOutstandingPayable(supplierId);
        return bal != null ? bal.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(2);
    }

    @Transactional(readOnly = true)
    public FinanceDtos.SupplierLedgerSummaryDto getSupplierLedgerSummary(Long supplierId) {
        SupplierProfile supplier = supplierProfileRepository.findById(supplierId)
                .orElseThrow(() -> new ResourceNotFoundException("Supplier not found: " + supplierId));
        List<SupplierLedgerEntry> entries = ledgerRepository.findBySupplierIdOrderByTransactionDateAscIdAsc(supplierId);

        BigDecimal totalPayables = entries.stream()
                .map(SupplierLedgerEntry::getPayableAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2, RoundingMode.HALF_UP);
        BigDecimal totalPayments = entries.stream()
                .map(SupplierLedgerEntry::getPaymentAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2, RoundingMode.HALF_UP);
        BigDecimal totalAdjustments = entries.stream()
                .map(SupplierLedgerEntry::getAdjustmentAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2, RoundingMode.HALF_UP);

        return FinanceDtos.SupplierLedgerSummaryDto.builder()
                .supplierId(supplierId)
                .supplierName(supplier.getSupplierName())
                .totalPayables(totalPayables)
                .totalPayments(totalPayments)
                .totalAdjustments(totalAdjustments)
                .outstandingPayable(totalPayables.subtract(totalPayments).subtract(totalAdjustments).setScale(2, RoundingMode.HALF_UP))
                .entries(entries.stream().map(this::toDto).toList())
                .build();
    }

    @Transactional(readOnly = true)
    public Page<FinanceDtos.SupplierLedgerEntryDto> searchEntries(
            Long supplierId,
            LocalDate fromDate,
            LocalDate toDate,
            SupplierLedgerEntryType entryType,
            int page,
            int size
    ) {
        return ledgerRepository.searchLedger(supplierId, fromDate, toDate, entryType, PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100)))
                .map(this::toDto);
    }

    public FinanceDtos.SupplierLedgerEntryDto toDto(SupplierLedgerEntry e) {
        return FinanceDtos.SupplierLedgerEntryDto.builder()
                .id(e.getId())
                .entryReference(e.getEntryReference())
                .supplierId(e.getSupplier().getId())
                .supplierName(e.getSupplier().getSupplierName())
                .purchaseOrderId(e.getPurchaseOrder() != null ? e.getPurchaseOrder().getId() : null)
                .poNumber(e.getPurchaseOrder() != null ? e.getPurchaseOrder().getPoNumber() : null)
                .goodsReceiptId(e.getGoodsReceipt() != null ? e.getGoodsReceipt().getId() : null)
                .grnNumber(e.getGoodsReceipt() != null ? e.getGoodsReceipt().getGrnNumber() : null)
                .supplierInvoiceReference(e.getSupplierInvoiceReference())
                .transactionDate(e.getTransactionDate())
                .entryType(e.getEntryType())
                .payableAmount(e.getPayableAmount())
                .paymentAmount(e.getPaymentAmount())
                .adjustmentAmount(e.getAdjustmentAmount())
                .dueDate(e.getDueDate())
                .businessPaymentId(e.getBusinessPayment() != null ? e.getBusinessPayment().getId() : null)
                .reversedEntryId(e.getReversedEntry() != null ? e.getReversedEntry().getId() : null)
                .notes(e.getNotes())
                .createdByName(e.getCreatedBy() != null ? e.getCreatedBy().getFullName() : "System")
                .createdAt(e.getCreatedAt())
                .build();
    }
}
