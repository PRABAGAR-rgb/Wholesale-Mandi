package com.freshbulk.service;

import com.freshbulk.dto.erp.FinanceDtos;
import com.freshbulk.entity.BusinessPayment;
import com.freshbulk.entity.CustomerLedgerEntry;
import com.freshbulk.entity.CustomerProfile;
import com.freshbulk.entity.Order;
import com.freshbulk.entity.User;
import com.freshbulk.enums.CustomerLedgerEntryType;
import com.freshbulk.exception.BadRequestException;
import com.freshbulk.exception.ResourceNotFoundException;
import com.freshbulk.repository.CustomerLedgerEntryRepository;
import com.freshbulk.repository.CustomerProfileRepository;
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
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

/**
 * Append-only customer accounts receivable ledger. Posted entries are never deleted or silently edited;
 * corrections are recorded via authorized reversal entries.
 */
@Service
@RequiredArgsConstructor
public class CustomerLedgerService {

    private final CustomerLedgerEntryRepository ledgerRepository;
    private final CustomerProfileRepository customerProfileRepository;
    private final UserRepository userRepository;
    private final ErpNumberService numberService;
    private final ErpAuditService erpAuditService;
    private final BusinessSettingsService settingsService;

    @Transactional
    public CustomerLedgerEntry postEntry(
            User customer,
            CustomerLedgerEntryType entryType,
            BigDecimal debitAmount,
            BigDecimal creditAmount,
            LocalDate transactionDate,
            LocalDate dueDate,
            Order order,
            BusinessPayment payment,
            CustomerLedgerEntry reversedEntry,
            String description,
            User actor
    ) {
        BigDecimal debit = debitAmount != null ? debitAmount.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(2);
        BigDecimal credit = creditAmount != null ? creditAmount.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(2);
        if (debit.compareTo(BigDecimal.ZERO) < 0 || credit.compareTo(BigDecimal.ZERO) < 0) {
            throw new BadRequestException("Ledger debit and credit amounts cannot be negative");
        }
        if (debit.compareTo(BigDecimal.ZERO) == 0 && credit.compareTo(BigDecimal.ZERO) == 0) {
            throw new BadRequestException("Ledger entry must have a non-zero debit or credit amount");
        }

        LocalDate txDate = transactionDate != null
                ? transactionDate
                : LocalDate.now(settingsService.getConfiguredZone());

        CustomerLedgerEntry entry = new CustomerLedgerEntry();
        entry.setCustomer(customer);
        entry.setEntryReference(numberService.nextNumber("CL"));
        entry.setTransactionDate(txDate);
        entry.setEntryType(entryType);
        entry.setDebitAmount(debit);
        entry.setCreditAmount(credit);
        entry.setCurrency(settingsService.getOrInitializeSettings().getCurrency());
        entry.setDueDate(dueDate);
        entry.setOrder(order);
        entry.setBusinessPayment(payment);
        entry.setReversedEntry(reversedEntry);
        entry.setDescription(description);
        entry.setCreatedBy(actor);
        return ledgerRepository.save(entry);
    }

    @Transactional
    public CustomerLedgerEntry postCreditSaleForOrder(Order order, int creditPeriodDays, User actor) {
        if (ledgerRepository.existsByOrderIdAndEntryType(order.getId(), CustomerLedgerEntryType.CREDIT_SALE)) {
            return null; // prevent duplicate receivable recognition
        }
        LocalDate txDate = LocalDate.now(settingsService.getConfiguredZone());
        LocalDate dueDate = creditPeriodDays > 0 ? txDate.plusDays(creditPeriodDays) : txDate;
        return postEntry(
                order.getCustomer(),
                CustomerLedgerEntryType.CREDIT_SALE,
                order.getTotalAmount(),
                BigDecimal.ZERO,
                txDate,
                dueDate,
                order,
                null,
                null,
                "Credit order recognized receivable for " + order.getOrderNumber(),
                actor
        );
    }

    @Transactional
    public CustomerLedgerEntry postPaymentReceipt(BusinessPayment payment, User actor) {
        if (ledgerRepository.existsByBusinessPaymentIdAndEntryType(payment.getId(), CustomerLedgerEntryType.PAYMENT_RECEIPT)) {
            return null;
        }
        return postEntry(
                payment.getCustomer(),
                CustomerLedgerEntryType.PAYMENT_RECEIPT,
                BigDecimal.ZERO,
                payment.getAmount(),
                payment.getPaymentDate(),
                null,
                null,
                payment,
                null,
                "Customer payment receipt " + payment.getPaymentReference() + " (" + payment.getPaymentMethod().name() + ")",
                actor
        );
    }

    @Transactional
    public CustomerLedgerEntry recordAdjustment(
            Long customerId,
            FinanceDtos.CustomerLedgerAdjustmentRequest req,
            Long actorUserId,
            HttpServletRequest httpRequest
    ) {
        User customer = userRepository.findById(customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found: " + customerId));
        User actor = userRepository.findById(actorUserId).orElse(null);

        BigDecimal debit = BigDecimal.ZERO;
        BigDecimal credit = BigDecimal.ZERO;
        if (req.getEntryType() == CustomerLedgerEntryType.OPENING_BALANCE) {
            debit = req.getAmount();
        } else if (req.getEntryType() == CustomerLedgerEntryType.CREDIT_ADJUSTMENT) {
            credit = req.getAmount();
        } else {
            throw new BadRequestException("Direct adjustments support OPENING_BALANCE or CREDIT_ADJUSTMENT only");
        }

        CustomerLedgerEntry saved = postEntry(
                customer,
                req.getEntryType(),
                debit,
                credit,
                req.getTransactionDate(),
                req.getDueDate(),
                null,
                null,
                null,
                req.getDescription().trim(),
                actor
        );

        erpAuditService.record(
                actorUserId,
                "ADMIN",
                "CUSTOMER_LEDGER_ADJUSTMENT",
                "CUSTOMER_LEDGER",
                saved.getId(),
                null,
                Map.of("entryRef", saved.getEntryReference(), "type", saved.getEntryType().name(), "debit", debit, "credit", credit),
                req.getDescription(),
                httpRequest
        );
        return saved;
    }

    @Transactional
    public FinanceDtos.CustomerLedgerEntryDto reverseEntry(
            Long entryId,
            String reason,
            Long actorUserId,
            HttpServletRequest httpRequest
    ) {
        CustomerLedgerEntry original = ledgerRepository.findById(entryId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer ledger entry not found: " + entryId));
        if (original.getEntryType() == CustomerLedgerEntryType.REVERSAL) {
            throw new BadRequestException("Cannot reverse a reversal entry");
        }
        if (ledgerRepository.existsByReversedEntryId(original.getId())) {
            throw new BadRequestException("Ledger entry " + original.getEntryReference() + " has already been reversed");
        }

        User actor = userRepository.findById(actorUserId).orElse(null);
        CustomerLedgerEntry reversal = postEntry(
                original.getCustomer(),
                CustomerLedgerEntryType.REVERSAL,
                original.getCreditAmount(),
                original.getDebitAmount(),
                LocalDate.now(settingsService.getConfiguredZone()),
                null,
                original.getOrder(),
                original.getBusinessPayment(),
                original,
                "Reversal of " + original.getEntryReference() + ": " + reason.trim(),
                actor
        );

        erpAuditService.record(
                actorUserId,
                "ADMIN",
                "CUSTOMER_LEDGER_REVERSAL",
                "CUSTOMER_LEDGER",
                reversal.getId(),
                Map.of("reversedEntry", original.getEntryReference()),
                Map.of("reversalEntry", reversal.getEntryReference()),
                reason,
                httpRequest
        );
        return toDto(reversal);
    }

    @Transactional(readOnly = true)
    public BigDecimal getOutstandingBalance(Long customerId) {
        BigDecimal bal = ledgerRepository.calculateOutstandingBalance(customerId);
        return bal != null ? bal.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(2);
    }

    @Transactional(readOnly = true)
    public FinanceDtos.CustomerLedgerSummaryDto getCustomerLedgerSummary(Long customerId, FinanceDtos.CreditAccountDto creditDto) {
        User customer = userRepository.findById(customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found: " + customerId));
        CustomerProfile cp = customerProfileRepository.findByUserId(customerId).orElse(null);
        List<CustomerLedgerEntry> entries = ledgerRepository.findByCustomerIdOrderByTransactionDateAscIdAsc(customerId);

        BigDecimal totalDebits = entries.stream()
                .map(CustomerLedgerEntry::getDebitAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal totalCredits = entries.stream()
                .map(CustomerLedgerEntry::getCreditAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        return FinanceDtos.CustomerLedgerSummaryDto.builder()
                .customerId(customerId)
                .customerName(customer.getFullName())
                .businessName(cp != null ? cp.getBusinessName() : customer.getFullName())
                .totalDebits(totalDebits)
                .totalCredits(totalCredits)
                .outstandingBalance(totalDebits.subtract(totalCredits).setScale(2, RoundingMode.HALF_UP))
                .creditAccount(creditDto)
                .entries(entries.stream().map(this::toDto).toList())
                .build();
    }

    @Transactional(readOnly = true)
    public Page<FinanceDtos.CustomerLedgerEntryDto> searchEntries(
            Long customerId,
            LocalDate fromDate,
            LocalDate toDate,
            CustomerLedgerEntryType entryType,
            int page,
            int size
    ) {
        return ledgerRepository.searchLedger(customerId, fromDate, toDate, entryType, PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100)))
                .map(this::toDto);
    }

    public BigDecimal calculateOverdueAmount(Long customerId, int graceDays) {
        ZoneId zone = settingsService.getConfiguredZone();
        LocalDate cutoff = LocalDate.now(zone).minusDays(Math.max(0, graceDays));
        BigDecimal dueDebits = ledgerRepository.sumDueDebitsBeforeDate(customerId, cutoff);
        List<CustomerLedgerEntry> all = ledgerRepository.findByCustomerIdOrderByTransactionDateAscIdAsc(customerId);
        BigDecimal totalCredits = all.stream()
                .map(CustomerLedgerEntry::getCreditAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal overdue = dueDebits.subtract(totalCredits).max(BigDecimal.ZERO);
        return overdue.setScale(2, RoundingMode.HALF_UP);
    }

    public FinanceDtos.CustomerLedgerEntryDto toDto(CustomerLedgerEntry e) {
        return FinanceDtos.CustomerLedgerEntryDto.builder()
                .id(e.getId())
                .entryReference(e.getEntryReference())
                .customerId(e.getCustomer().getId())
                .customerName(e.getCustomer().getFullName())
                .transactionDate(e.getTransactionDate())
                .entryType(e.getEntryType())
                .debitAmount(e.getDebitAmount())
                .creditAmount(e.getCreditAmount())
                .currency(e.getCurrency())
                .dueDate(e.getDueDate())
                .orderId(e.getOrder() != null ? e.getOrder().getId() : null)
                .orderNumber(e.getOrder() != null ? e.getOrder().getOrderNumber() : null)
                .businessPaymentId(e.getBusinessPayment() != null ? e.getBusinessPayment().getId() : null)
                .paymentReference(e.getBusinessPayment() != null ? e.getBusinessPayment().getPaymentReference() : null)
                .reversedEntryId(e.getReversedEntry() != null ? e.getReversedEntry().getId() : null)
                .description(e.getDescription())
                .createdByName(e.getCreatedBy() != null ? e.getCreatedBy().getFullName() : "System")
                .createdAt(e.getCreatedAt())
                .build();
    }
}
