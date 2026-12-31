package com.freshbulk.service;

import com.freshbulk.dto.erp.FinanceDtos;
import com.freshbulk.entity.CustomerCreditAccount;
import com.freshbulk.entity.CustomerCreditCommitment;
import com.freshbulk.entity.CustomerProfile;
import com.freshbulk.entity.Order;
import com.freshbulk.entity.User;
import com.freshbulk.enums.AccountStatus;
import com.freshbulk.enums.CreditCommitmentStatus;
import com.freshbulk.enums.CreditStatus;
import com.freshbulk.enums.CustomerSegment;
import com.freshbulk.enums.EmailType;
import com.freshbulk.enums.NotificationType;
import com.freshbulk.exception.BadRequestException;
import com.freshbulk.exception.ForbiddenActionException;
import com.freshbulk.exception.ResourceNotFoundException;
import com.freshbulk.repository.CustomerCreditAccountRepository;
import com.freshbulk.repository.CustomerCreditCommitmentRepository;
import com.freshbulk.repository.CustomerProfileRepository;
import com.freshbulk.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.Map;

/**
 * Business credit management and concurrent-safe credit commitment / receivable transition service.
 * Credit is disabled by default and can only be approved by authorized administrators.
 */
@Service
@RequiredArgsConstructor
public class CreditManagementService {

    private final CustomerCreditAccountRepository creditAccountRepository;
    private final CustomerCreditCommitmentRepository commitmentRepository;
    private final CustomerProfileRepository customerProfileRepository;
    private final UserRepository userRepository;
    private final CustomerLedgerService customerLedgerService;
    private final ErpAuditService erpAuditService;
    private final NotificationService notificationService;
    private final EmailNotificationService emailNotificationService;

    @Transactional
    public FinanceDtos.CreditAccountDto configureCreditAccount(
            Long customerId,
            FinanceDtos.CreditApproveRequest req,
            Long approverUserId,
            HttpServletRequest httpRequest
    ) {
        if (approverUserId != null && approverUserId.equals(customerId)) {
            throw new ForbiddenActionException("Customers cannot approve or modify their own credit limit");
        }
        User customer = userRepository.findById(customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found: " + customerId));
        User approver = userRepository.findById(approverUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Approver not found"));

        CustomerCreditAccount account = creditAccountRepository.findByCustomerIdForUpdate(customerId)
                .orElseGet(() -> {
                    CustomerCreditAccount acc = new CustomerCreditAccount();
                    acc.setCustomer(customer);
                    return acc;
                });

        BigDecimal prevLimit = account.getCreditLimit();
        CreditStatus prevStatus = account.getCreditStatus();

        boolean enabled = Boolean.TRUE.equals(req.getCreditEnabled()) && req.getCreditStatus() == CreditStatus.ACTIVE;
        account.setCreditEnabled(enabled);
        account.setCreditStatus(req.getCreditStatus());
        account.setCreditLimit(req.getCreditLimit().setScale(2, RoundingMode.HALF_UP));
        account.setCreditPeriodDays(req.getCreditPeriodDays());
        account.setMaxOverdueGraceDays(req.getMaxOverdueGraceDays());
        account.setBlockOnOverdue(req.isBlockOnOverdue());
        account.setInternalNotes(StringUtils.hasText(req.getInternalNotes()) ? req.getInternalNotes().trim() : null);

        boolean newlyApproved = prevStatus != CreditStatus.ACTIVE && req.getCreditStatus() == CreditStatus.ACTIVE;
        if (req.getCreditStatus() == CreditStatus.ACTIVE) {
            account.setApprovedBy(approver);
            account.setApprovedAt(Instant.now());
        }

        account = creditAccountRepository.save(account);

        CustomerProfile cp = customerProfileRepository.findByUserId(customerId).orElse(null);
        if (cp != null) {
            cp.setCreditLimit(account.getCreditLimit());
            cp.setCreditPeriodDays(account.getCreditPeriodDays());
            cp.setCreditStatus(account.getCreditStatus());
            cp.setCreditApprovedAt(account.getApprovedAt());
            cp.setCreditApprovedBy(approver.getId());
            cp.setCreditNotes(account.getInternalNotes());
            if (account.isCreditEnabled() && cp.getCustomerSegment() == CustomerSegment.NEW) {
                cp.setCustomerSegment(CustomerSegment.CREDIT_APPROVED);
            }
            customerProfileRepository.save(cp);
        }

        erpAuditService.record(
                approverUserId,
                "ADMIN",
                newlyApproved ? "CREDIT_APPROVED" : "CREDIT_LIMIT_CHANGED",
                "CUSTOMER_CREDIT",
                account.getId(),
                Map.of("status", prevStatus.name(), "limit", prevLimit),
                Map.of("status", account.getCreditStatus().name(), "limit", account.getCreditLimit(), "periodDays", account.getCreditPeriodDays()),
                req.getInternalNotes(),
                httpRequest
        );

        notificationService.notifyUser(
                customer,
                newlyApproved ? "Wholesale Credit Approved" : "Wholesale Credit Facility Updated",
                "Credit status: " + account.getCreditStatus().name() + " · Limit: INR " + account.getCreditLimit(),
                NotificationType.CREDIT_UPDATE,
                "CUSTOMER_CREDIT",
                account.getId()
        );

        emailNotificationService.queueErpNotification(
                customer,
                newlyApproved ? EmailType.CREDIT_APPROVED : EmailType.CREDIT_LIMIT_UPDATED,
                "CREDIT_" + account.getId() + "_" + System.currentTimeMillis(),
                "Arun Wholesale Mandi - Wholesale Credit Facility " + (newlyApproved ? "Approved" : "Updated"),
                "Your wholesale business credit facility configuration has been updated.",
                "CREDIT-" + customer.getId(),
                account.getCreditStatus().name(),
                "Credit Limit: INR " + account.getCreditLimit() + " | Credit Period: " + account.getCreditPeriodDays() + " days",
                "/customer/credit"
        );

        return toDto(account, cp);
    }

    /**
     * Pessimistically locks customer's credit account, validates eligibility, overdue threshold,
     * and available credit (limit - outstandingReceivables - pendingCommitments), then reserves exposure.
     */
    @Transactional
    public void reserveCreditForOrder(Order order) {
        User customer = order.getCustomer();
        if (customer.getAccountStatus() != AccountStatus.ACTIVE || !customer.isEmailVerified()) {
            throw new BadRequestException("Customer account must be active and verified to place credit orders");
        }

        CustomerCreditAccount account = creditAccountRepository.findByCustomerIdForUpdate(customer.getId())
                .orElseThrow(() -> new BadRequestException("Wholesale credit facility is not approved for your account"));

        if (!account.isCreditEnabled() || account.getCreditStatus() != CreditStatus.ACTIVE) {
            throw new BadRequestException("Customer credit account is " + account.getCreditStatus().name() + " and cannot accept credit purchases");
        }

        if (account.isBlockOnOverdue()) {
            BigDecimal overdue = customerLedgerService.calculateOverdueAmount(customer.getId(), account.getMaxOverdueGraceDays());
            if (overdue.compareTo(BigDecimal.ZERO) > 0) {
                throw new BadRequestException("Credit purchases are blocked due to an overdue balance of INR " + overdue);
            }
        }

        BigDecimal outstanding = customerLedgerService.getOutstandingBalance(customer.getId());
        BigDecimal pendingCommitments = commitmentRepository.sumCommittedByCustomerAndStatus(
                customer.getId(), CreditCommitmentStatus.RESERVED);
        BigDecimal available = account.getCreditLimit()
                .subtract(outstanding)
                .subtract(pendingCommitments != null ? pendingCommitments : BigDecimal.ZERO)
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal orderAmount = order.getTotalAmount().setScale(2, RoundingMode.HALF_UP);
        if (available.compareTo(orderAmount) < 0) {
            throw new BadRequestException(
                    "Insufficient available credit. Available: INR " + available.max(BigDecimal.ZERO) + ", Order Total: INR " + orderAmount);
        }

        CustomerCreditCommitment commitment = new CustomerCreditCommitment();
        commitment.setCreditAccount(account);
        commitment.setOrder(order);
        commitment.setCommittedAmount(orderAmount);
        commitment.setStatus(CreditCommitmentStatus.RESERVED);
        commitmentRepository.save(commitment);
    }

    /**
     * Converts a pending credit commitment (RESERVED) into a recognized receivable (RECOGNIZED + CustomerLedgerEntry)
     * inside one transaction so pending commitment and receivable are never double-counted.
     */
    @Transactional
    public void recognizeReceivableOnFulfillment(Order order, User actor) {
        CustomerCreditCommitment commitment = commitmentRepository.findByOrderId(order.getId()).orElse(null);
        if (commitment == null || commitment.getStatus() == CreditCommitmentStatus.RECOGNIZED) {
            return;
        }
        if (commitment.getStatus() == CreditCommitmentStatus.RELEASED) {
            return;
        }
        int periodDays = commitment.getCreditAccount().getCreditPeriodDays();
        commitment.setStatus(CreditCommitmentStatus.RECOGNIZED);
        commitmentRepository.save(commitment);
        customerLedgerService.postCreditSaleForOrder(order, periodDays, actor);
    }

    @Transactional
    public void releaseCommitmentOnCancel(Order order) {
        CustomerCreditCommitment commitment = commitmentRepository.findByOrderId(order.getId()).orElse(null);
        if (commitment == null || commitment.getStatus() != CreditCommitmentStatus.RESERVED) {
            return;
        }
        commitment.setStatus(CreditCommitmentStatus.RELEASED);
        commitmentRepository.save(commitment);
    }

    @Transactional(readOnly = true)
    public FinanceDtos.CreditAccountDto getCustomerCreditSummary(Long customerId) {
        CustomerProfile cp = customerProfileRepository.findByUserId(customerId).orElse(null);
        CustomerCreditAccount account = creditAccountRepository.findByCustomerId(customerId).orElse(null);
        if (account == null) {
            User customer = userRepository.findById(customerId)
                    .orElseThrow(() -> new ResourceNotFoundException("Customer not found: " + customerId));
            BigDecimal outstanding = customerLedgerService.getOutstandingBalance(customerId);
            return FinanceDtos.CreditAccountDto.builder()
                    .customerId(customerId)
                    .customerName(customer.getFullName())
                    .customerEmail(customer.getEmail())
                    .businessName(cp != null ? cp.getBusinessName() : customer.getFullName())
                    .creditEnabled(false)
                    .creditStatus(CreditStatus.NOT_APPROVED)
                    .creditLimit(BigDecimal.ZERO.setScale(2))
                    .creditPeriodDays(0)
                    .maxOverdueGraceDays(0)
                    .blockOnOverdue(true)
                    .outstandingReceivables(outstanding)
                    .pendingCreditCommitments(BigDecimal.ZERO.setScale(2))
                    .availableCredit(BigDecimal.ZERO.setScale(2))
                    .overdueBalance(BigDecimal.ZERO.setScale(2))
                    .build();
        }
        return toDto(account, cp);
    }

    @Transactional(readOnly = true)
    public Page<FinanceDtos.CreditAccountDto> searchCreditAccounts(CreditStatus status, String search, int page, int size) {
        return creditAccountRepository.searchCreditAccounts(status, search, PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100)))
                .map(acc -> toDto(acc, customerProfileRepository.findByUserId(acc.getCustomer().getId()).orElse(null)));
    }

    private FinanceDtos.CreditAccountDto toDto(CustomerCreditAccount acc, CustomerProfile cp) {
        Long cid = acc.getCustomer().getId();
        BigDecimal outstanding = customerLedgerService.getOutstandingBalance(cid);
        BigDecimal pending = commitmentRepository.sumCommittedByCustomerAndStatus(cid, CreditCommitmentStatus.RESERVED);
        BigDecimal safePending = pending != null ? pending.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(2);
        BigDecimal available = acc.isCreditEnabled() && acc.getCreditStatus() == CreditStatus.ACTIVE
                ? acc.getCreditLimit().subtract(outstanding).subtract(safePending).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2);
        BigDecimal overdue = customerLedgerService.calculateOverdueAmount(cid, acc.getMaxOverdueGraceDays());

        return FinanceDtos.CreditAccountDto.builder()
                .id(acc.getId())
                .customerId(cid)
                .customerName(acc.getCustomer().getFullName())
                .customerEmail(acc.getCustomer().getEmail())
                .businessName(cp != null ? cp.getBusinessName() : acc.getCustomer().getFullName())
                .creditEnabled(acc.isCreditEnabled())
                .creditStatus(acc.getCreditStatus())
                .creditLimit(acc.getCreditLimit())
                .creditPeriodDays(acc.getCreditPeriodDays())
                .maxOverdueGraceDays(acc.getMaxOverdueGraceDays())
                .blockOnOverdue(acc.isBlockOnOverdue())
                .outstandingReceivables(outstanding)
                .pendingCreditCommitments(safePending)
                .availableCredit(available)
                .overdueBalance(overdue)
                .approvedByName(acc.getApprovedBy() != null ? acc.getApprovedBy().getFullName() : null)
                .approvedAt(acc.getApprovedAt())
                .internalNotes(acc.getInternalNotes())
                .build();
    }
}
