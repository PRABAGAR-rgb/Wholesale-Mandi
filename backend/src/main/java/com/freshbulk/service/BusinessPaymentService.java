package com.freshbulk.service;

import com.freshbulk.dto.common.PagedResponse;
import com.freshbulk.dto.erp.BusinessReportDtos;
import com.freshbulk.dto.erp.FinanceDtos;
import com.freshbulk.entity.BusinessPayment;
import com.freshbulk.entity.CustomerLedgerEntry;
import com.freshbulk.entity.GoodsReceipt;
import com.freshbulk.entity.Order;
import com.freshbulk.entity.PaymentAllocation;
import com.freshbulk.entity.PurchaseOrder;
import com.freshbulk.entity.SupplierProfile;
import com.freshbulk.entity.User;
import com.freshbulk.enums.EmailType;
import com.freshbulk.enums.NotificationType;
import com.freshbulk.enums.PaymentPartyType;
import com.freshbulk.enums.PaymentStatus;
import com.freshbulk.enums.PaymentVerificationStatus;
import com.freshbulk.exception.BadRequestException;
import com.freshbulk.exception.DuplicateResourceException;
import com.freshbulk.exception.ResourceNotFoundException;
import com.freshbulk.repository.BusinessPaymentRepository;
import com.freshbulk.repository.CustomerLedgerEntryRepository;
import com.freshbulk.repository.GoodsReceiptRepository;
import com.freshbulk.repository.OrderRepository;
import com.freshbulk.repository.PaymentAllocationRepository;
import com.freshbulk.repository.PurchaseOrderRepository;
import com.freshbulk.repository.SupplierLedgerEntryRepository;
import com.freshbulk.repository.SupplierProfileRepository;
import com.freshbulk.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Manual business payment recording, allocation, confirmation, reversal, and payment aging service.
 * Never confirms payments without authorized action and never trusts client-supplied balances.
 */
@Service
@RequiredArgsConstructor
public class BusinessPaymentService {

    private final BusinessPaymentRepository paymentRepository;
    private final PaymentAllocationRepository allocationRepository;
    private final OrderRepository orderRepository;
    private final PurchaseOrderRepository purchaseOrderRepository;
    private final GoodsReceiptRepository goodsReceiptRepository;
    private final UserRepository userRepository;
    private final SupplierProfileRepository supplierProfileRepository;
    private final CustomerLedgerService customerLedgerService;
    private final SupplierLedgerService supplierLedgerService;
    private final CustomerLedgerEntryRepository customerLedgerRepository;
    private final SupplierLedgerEntryRepository supplierLedgerRepository;
    private final ErpNumberService numberService;
    private final BusinessSettingsService settingsService;
    private final ErpAuditService erpAuditService;
    private final NotificationService notificationService;
    private final EmailNotificationService emailNotificationService;

    @Transactional
    public FinanceDtos.BusinessPaymentDto recordPayment(
            FinanceDtos.RecordPaymentRequest req,
            Long actorUserId,
            HttpServletRequest httpRequest
    ) {
        if (StringUtils.hasText(req.getExternalReference())) {
            String extRef = req.getExternalReference().trim();
            if (paymentRepository.existsByExternalReferenceIgnoreCaseAndVerificationStatusNot(extRef, PaymentVerificationStatus.REVERSED)) {
                throw new DuplicateResourceException("Duplicate payment external reference: " + extRef);
            }
        }

        User recorder = userRepository.findById(actorUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Authenticated user not found"));

        User customer = null;
        SupplierProfile supplier = null;
        if (req.getPartyType() == PaymentPartyType.CUSTOMER) {
            if (req.getCustomerId() == null) {
                throw new BadRequestException("customerId is required for CUSTOMER payments");
            }
            customer = userRepository.findById(req.getCustomerId())
                    .orElseThrow(() -> new ResourceNotFoundException("Customer not found: " + req.getCustomerId()));
        } else {
            if (req.getSupplierId() == null) {
                throw new BadRequestException("supplierId is required for SUPPLIER payments");
            }
            supplier = supplierProfileRepository.findById(req.getSupplierId())
                    .orElseThrow(() -> new ResourceNotFoundException("Supplier not found: " + req.getSupplierId()));
        }

        BigDecimal paymentAmount = req.getAmount().setScale(2, RoundingMode.HALF_UP);
        BigDecimal totalAlloc = BigDecimal.ZERO;
        if (req.getAllocations() != null) {
            for (FinanceDtos.PaymentAllocationInput alloc : req.getAllocations()) {
                totalAlloc = totalAlloc.add(alloc.getAllocatedAmount().setScale(2, RoundingMode.HALF_UP));
            }
            if (totalAlloc.compareTo(paymentAmount) > 0) {
                throw new BadRequestException("Total allocated amount (" + totalAlloc + ") cannot exceed payment amount (" + paymentAmount + ")");
            }
        }

        BusinessPayment payment = new BusinessPayment();
        payment.setPaymentReference(numberService.nextNumber("PAY"));
        payment.setPartyType(req.getPartyType());
        payment.setCustomer(customer);
        payment.setSupplier(supplier);
        payment.setPaymentMethod(req.getPaymentMethod());
        payment.setAmount(paymentAmount);
        payment.setAllocatedAmount(totalAlloc.setScale(2, RoundingMode.HALF_UP));
        payment.setPaymentDate(req.getPaymentDate() != null ? req.getPaymentDate() : LocalDate.now(settingsService.getConfiguredZone()));
        payment.setExternalReference(StringUtils.hasText(req.getExternalReference()) ? req.getExternalReference().trim() : null);
        payment.setNotes(StringUtils.hasText(req.getNotes()) ? req.getNotes().trim() : null);
        payment.setRecordedBy(recorder);
        payment.setVerificationStatus(PaymentVerificationStatus.PENDING_VERIFICATION);
        payment = paymentRepository.save(payment);

        if (req.getAllocations() != null) {
            saveAllocations(payment, req.getAllocations());
        }

        erpAuditService.record(
                actorUserId,
                "ADMIN",
                "PAYMENT_RECORDED",
                "BUSINESS_PAYMENT",
                payment.getId(),
                null,
                Map.of("paymentRef", payment.getPaymentReference(), "partyType", payment.getPartyType().name(), "amount", payment.getAmount(), "status", payment.getVerificationStatus().name()),
                req.getNotes(),
                httpRequest
        );

        if (req.isConfirmImmediately()) {
            return confirmPayment(payment.getId(), actorUserId, httpRequest);
        }

        return getPayment(payment.getId());
    }

    @Transactional
    public FinanceDtos.BusinessPaymentDto confirmPayment(Long paymentId, Long verifierUserId, HttpServletRequest httpRequest) {
        BusinessPayment payment = paymentRepository.findByIdForUpdate(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found: " + paymentId));
        if (payment.getVerificationStatus() == PaymentVerificationStatus.CONFIRMED) {
            return getPayment(payment.getId());
        }
        if (payment.getVerificationStatus() == PaymentVerificationStatus.REVERSED) {
            throw new BadRequestException("Reversed payment cannot be confirmed");
        }

        User verifier = userRepository.findById(verifierUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Verifier not found"));

        payment.setVerificationStatus(PaymentVerificationStatus.CONFIRMED);
        payment.setVerifiedBy(verifier);
        payment.setVerifiedAt(Instant.now());
        payment = paymentRepository.save(payment);

        if (payment.getPartyType() == PaymentPartyType.CUSTOMER) {
            customerLedgerService.postPaymentReceipt(payment, verifier);
            refreshAllocatedOrderStatuses(payment);
            notificationService.notifyUser(
                    payment.getCustomer(),
                    "Payment Received: " + payment.getPaymentReference(),
                    "Payment of INR " + payment.getAmount() + " via " + payment.getPaymentMethod().name() + " has been confirmed.",
                    NotificationType.PAYMENT_UPDATE,
                    "BUSINESS_PAYMENT",
                    payment.getId()
            );
            emailNotificationService.queueErpNotification(
                    payment.getCustomer(),
                    EmailType.PAYMENT_RECEIVED,
                    "PAY_CONF_" + payment.getId(),
                    "Arun Wholesale Mandi - Payment Receipt (" + payment.getPaymentReference() + ")",
                    "Thank you! Your wholesale payment has been verified and posted to your ledger.",
                    payment.getPaymentReference(),
                    "CONFIRMED",
                    "Amount: INR " + payment.getAmount() + " | Method: " + payment.getPaymentMethod().name() + " | Date: " + payment.getPaymentDate(),
                    "/customer/payments"
            );
        } else {
            supplierLedgerService.postSupplierPayment(payment, verifier);
            refreshAllocatedPurchaseOrderStatuses(payment);
            notificationService.notifyUser(
                    payment.getSupplier().getUser(),
                    "Supplier Payment Recorded: " + payment.getPaymentReference(),
                    "Payment of INR " + payment.getAmount() + " via " + payment.getPaymentMethod().name() + " has been confirmed.",
                    NotificationType.PAYMENT_UPDATE,
                    "BUSINESS_PAYMENT",
                    payment.getId()
            );
            emailNotificationService.queueErpNotification(
                    payment.getSupplier().getUser(),
                    EmailType.SUPPLIER_PAYMENT_RECORDED,
                    "SUP_PAY_CONF_" + payment.getId(),
                    "Arun Wholesale Mandi - Supplier Payment Confirmation (" + payment.getPaymentReference() + ")",
                    "A manual settlement payment has been posted to your supplier payable ledger.",
                    payment.getPaymentReference(),
                    "CONFIRMED",
                    "Amount: INR " + payment.getAmount() + " | Method: " + payment.getPaymentMethod().name() + " | Date: " + payment.getPaymentDate(),
                    "/supplier/payments"
            );
        }

        erpAuditService.record(
                verifierUserId,
                "ADMIN",
                "PAYMENT_CONFIRMED",
                "BUSINESS_PAYMENT",
                payment.getId(),
                Map.of("status", PaymentVerificationStatus.PENDING_VERIFICATION.name()),
                Map.of("status", PaymentVerificationStatus.CONFIRMED.name(), "amount", payment.getAmount()),
                "Manual payment confirmed",
                httpRequest
        );

        return getPayment(payment.getId());
    }

    @Transactional
    public FinanceDtos.BusinessPaymentDto reversePayment(
            Long paymentId,
            String reason,
            Long actorUserId,
            HttpServletRequest httpRequest
    ) {
        BusinessPayment payment = paymentRepository.findByIdForUpdate(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found: " + paymentId));
        if (payment.getVerificationStatus() == PaymentVerificationStatus.REVERSED) {
            throw new BadRequestException("Payment is already reversed");
        }
        User actor = userRepository.findById(actorUserId).orElse(null);
        PaymentVerificationStatus prev = payment.getVerificationStatus();

        payment.setVerificationStatus(PaymentVerificationStatus.REVERSED);
        payment.setReversedBy(actor);
        payment.setReversedAt(Instant.now());
        payment.setReversalReason(reason.trim());
        payment = paymentRepository.save(payment);

        if (prev == PaymentVerificationStatus.CONFIRMED) {
            if (payment.getPartyType() == PaymentPartyType.CUSTOMER) {
                customerLedgerRepository.findByCustomerIdOrderByTransactionDateAscIdAsc(payment.getCustomer().getId())
                        .stream()
                        .filter(e -> e.getBusinessPayment() != null && e.getBusinessPayment().getId().equals(paymentId))
                        .findFirst()
                        .ifPresent(orig -> customerLedgerService.reverseEntry(orig.getId(), reason, actorUserId, httpRequest));
                refreshAllocatedOrderStatuses(payment);
            } else {
                supplierLedgerRepository.findBySupplierIdOrderByTransactionDateAscIdAsc(payment.getSupplier().getId())
                        .stream()
                        .filter(e -> e.getBusinessPayment() != null && e.getBusinessPayment().getId().equals(paymentId))
                        .findFirst()
                        .ifPresent(orig -> supplierLedgerService.reverseEntry(orig.getId(), reason, actorUserId, httpRequest));
                refreshAllocatedPurchaseOrderStatuses(payment);
            }
        }

        erpAuditService.record(
                actorUserId,
                "ADMIN",
                "PAYMENT_REVERSED",
                "BUSINESS_PAYMENT",
                payment.getId(),
                Map.of("status", prev.name()),
                Map.of("status", PaymentVerificationStatus.REVERSED.name()),
                reason,
                httpRequest
        );
        return getPayment(payment.getId());
    }

    @Transactional(readOnly = true)
    public FinanceDtos.BusinessPaymentDto getPayment(Long paymentId) {
        BusinessPayment p = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found: " + paymentId));
        return toDto(p, allocationRepository.findByBusinessPaymentIdOrderByIdAsc(paymentId));
    }

    @Transactional(readOnly = true)
    public PagedResponse<FinanceDtos.BusinessPaymentDto> searchPayments(
            PaymentPartyType partyType,
            Long customerId,
            Long supplierId,
            PaymentVerificationStatus status,
            LocalDate fromDate,
            LocalDate toDate,
            String search,
            int page,
            int size
    ) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 50));
        Page<BusinessPayment> pPage = paymentRepository.searchPayments(
                partyType, customerId, supplierId, status, fromDate, toDate,
                StringUtils.hasText(search) ? search.trim() : null, pageable);
        List<FinanceDtos.BusinessPaymentDto> dtos = pPage.getContent().stream()
                .map(p -> toDto(p, allocationRepository.findByBusinessPaymentIdOrderByIdAsc(p.getId())))
                .toList();
        return PagedResponse.fromPage(new PageImpl<>(dtos, pageable, pPage.getTotalElements()));
    }

    @Transactional(readOnly = true)
    public BusinessReportDtos.PaymentAgingReportDto generateAgingReport(PaymentPartyType partyType) {
        LocalDate today = LocalDate.now(settingsService.getConfiguredZone());
        BigDecimal notYetDue = BigDecimal.ZERO;
        BigDecimal d1To15 = BigDecimal.ZERO;
        BigDecimal d16To30 = BigDecimal.ZERO;
        BigDecimal d31To60 = BigDecimal.ZERO;
        BigDecimal over60 = BigDecimal.ZERO;
        List<BusinessReportDtos.AgingBucketRowDto> rows = new ArrayList<>();

        if (partyType == null || partyType == PaymentPartyType.CUSTOMER) {
            List<CustomerLedgerEntry> all = customerLedgerRepository.findAll();
            // Aggregate per customer
            Map<Long, List<CustomerLedgerEntry>> byCustomer = new java.util.LinkedHashMap<>();
            for (CustomerLedgerEntry e : all) {
                byCustomer.computeIfAbsent(e.getCustomer().getId(), k -> new ArrayList<>()).add(e);
            }
            for (Map.Entry<Long, List<CustomerLedgerEntry>> entry : byCustomer.entrySet()) {
                BigDecimal balance = customerLedgerService.getOutstandingBalance(entry.getKey());
                if (balance.compareTo(BigDecimal.ZERO) <= 0) continue;
                CustomerLedgerEntry oldestDebit = entry.getValue().stream()
                        .filter(e -> e.getDebitAmount().compareTo(BigDecimal.ZERO) > 0 && e.getDueDate() != null)
                        .findFirst().orElse(entry.getValue().get(0));
                LocalDate dueDate = oldestDebit.getDueDate() != null ? oldestDebit.getDueDate() : oldestDebit.getTransactionDate();
                long overdueDays = ChronoUnit.DAYS.between(dueDate, today);
                String bucket = classifyBucket(overdueDays);
                if (overdueDays <= 0) notYetDue = notYetDue.add(balance);
                else if (overdueDays <= 15) d1To15 = d1To15.add(balance);
                else if (overdueDays <= 30) d16To30 = d16To30.add(balance);
                else if (overdueDays <= 60) d31To60 = d31To60.add(balance);
                else over60 = over60.add(balance);

                rows.add(BusinessReportDtos.AgingBucketRowDto.builder()
                        .partyType("CUSTOMER")
                        .partyId(entry.getKey())
                        .partyName(oldestDebit.getCustomer().getFullName())
                        .referenceNumber(oldestDebit.getEntryReference())
                        .dueDate(dueDate)
                        .overdueDays(Math.max(0, overdueDays))
                        .agingBucket(bucket)
                        .outstandingAmount(balance)
                        .build());
            }
        }

        if (partyType == null || partyType == PaymentPartyType.SUPPLIER) {
            supplierProfileRepository.findAll().forEach(sp -> {
                BigDecimal payable = supplierLedgerService.getOutstandingPayable(sp.getId());
                if (payable.compareTo(BigDecimal.ZERO) <= 0) return;
                var entries = supplierLedgerRepository.findBySupplierIdOrderByTransactionDateAscIdAsc(sp.getId());
                var oldest = entries.stream()
                        .filter(e -> e.getPayableAmount().compareTo(BigDecimal.ZERO) > 0 && e.getDueDate() != null)
                        .findFirst().orElse(entries.isEmpty() ? null : entries.get(0));
                LocalDate dueDate = oldest != null && oldest.getDueDate() != null ? oldest.getDueDate() : today;
                long overdueDays = ChronoUnit.DAYS.between(dueDate, today);
                String bucket = classifyBucket(overdueDays);
                rows.add(BusinessReportDtos.AgingBucketRowDto.builder()
                        .partyType("SUPPLIER")
                        .partyId(sp.getId())
                        .partyName(sp.getSupplierName())
                        .referenceNumber(oldest != null ? oldest.getEntryReference() : "SUP-" + sp.getId())
                        .dueDate(dueDate)
                        .overdueDays(Math.max(0, overdueDays))
                        .agingBucket(bucket)
                        .outstandingAmount(payable)
                        .build());
            });
            for (BusinessReportDtos.AgingBucketRowDto row : rows) {
                if ("SUPPLIER".equals(row.getPartyType())) {
                    BigDecimal amt = row.getOutstandingAmount();
                    long od = row.getDueDate().isBefore(today) ? ChronoUnit.DAYS.between(row.getDueDate(), today) : 0;
                    if (od <= 0) notYetDue = notYetDue.add(amt);
                    else if (od <= 15) d1To15 = d1To15.add(amt);
                    else if (od <= 30) d16To30 = d16To30.add(amt);
                    else if (od <= 60) d31To60 = d31To60.add(amt);
                    else over60 = over60.add(amt);
                }
            }
        }

        BigDecimal total = notYetDue.add(d1To15).add(d16To30).add(d31To60).add(over60).setScale(2, RoundingMode.HALF_UP);
        return BusinessReportDtos.PaymentAgingReportDto.builder()
                .notYetDue(notYetDue.setScale(2, RoundingMode.HALF_UP))
                .days1To15(d1To15.setScale(2, RoundingMode.HALF_UP))
                .days16To30(d16To30.setScale(2, RoundingMode.HALF_UP))
                .days31To60(d31To60.setScale(2, RoundingMode.HALF_UP))
                .over60Days(over60.setScale(2, RoundingMode.HALF_UP))
                .totalOutstanding(total)
                .rows(rows)
                .build();
    }

    private String classifyBucket(long overdueDays) {
        if (overdueDays <= 0) return "NOT_YET_DUE";
        if (overdueDays <= 15) return "1_TO_15_DAYS";
        if (overdueDays <= 30) return "16_TO_30_DAYS";
        if (overdueDays <= 60) return "31_TO_60_DAYS";
        return "OVER_60_DAYS";
    }

    private void saveAllocations(BusinessPayment payment, List<FinanceDtos.PaymentAllocationInput> inputs) {
        for (FinanceDtos.PaymentAllocationInput input : inputs) {
            PaymentAllocation pa = new PaymentAllocation();
            pa.setBusinessPayment(payment);
            BigDecimal amt = input.getAllocatedAmount().setScale(2, RoundingMode.HALF_UP);

            if (payment.getPartyType() == PaymentPartyType.CUSTOMER) {
                if (input.getOrderId() == null) {
                    throw new BadRequestException("orderId is required when allocating a customer payment");
                }
                Order order = orderRepository.findById(input.getOrderId())
                        .orElseThrow(() -> new ResourceNotFoundException("Order not found: " + input.getOrderId()));
                if (!order.getCustomer().getId().equals(payment.getCustomer().getId())) {
                    throw new BadRequestException("Order " + order.getOrderNumber() + " does not belong to the selected customer");
                }
                BigDecimal alreadyPaid = allocationRepository.sumConfirmedAllocatedForOrder(order.getId());
                if (alreadyPaid.add(amt).compareTo(order.getTotalAmount()) > 0) {
                    throw new BadRequestException("Payment allocation exceeds remaining balance on order " + order.getOrderNumber());
                }
                pa.setOrder(order);
            } else {
                if (input.getPurchaseOrderId() == null) {
                    throw new BadRequestException("purchaseOrderId is required when allocating a supplier payment");
                }
                PurchaseOrder po = purchaseOrderRepository.findById(input.getPurchaseOrderId())
                        .orElseThrow(() -> new ResourceNotFoundException("Purchase order not found: " + input.getPurchaseOrderId()));
                if (!po.getSupplier().getId().equals(payment.getSupplier().getId())) {
                    throw new BadRequestException("Purchase order " + po.getPoNumber() + " does not belong to the selected supplier");
                }
                if (input.getGoodsReceiptId() != null) {
                    GoodsReceipt grn = goodsReceiptRepository.findById(input.getGoodsReceiptId())
                            .orElseThrow(() -> new ResourceNotFoundException("Goods receipt not found: " + input.getGoodsReceiptId()));
                    pa.setGoodsReceipt(grn);
                }
                pa.setPurchaseOrder(po);
            }
            pa.setAllocatedAmount(amt);
            allocationRepository.save(pa);
        }
    }

    private void refreshAllocatedOrderStatuses(BusinessPayment payment) {
        for (PaymentAllocation pa : allocationRepository.findByBusinessPaymentIdOrderByIdAsc(payment.getId())) {
            if (pa.getOrder() == null) continue;
            Order order = orderRepository.findByIdForUpdate(pa.getOrder().getId()).orElse(null);
            if (order == null) continue;
            BigDecimal paid = allocationRepository.sumConfirmedAllocatedForOrder(order.getId());
            if (paid.compareTo(order.getTotalAmount()) >= 0) {
                order.setPaymentStatus(PaymentStatus.PAID);
            } else if (paid.compareTo(BigDecimal.ZERO) > 0) {
                order.setPaymentStatus(PaymentStatus.PARTIALLY_PAID);
            } else {
                order.setPaymentStatus(PaymentStatus.PENDING);
            }
            orderRepository.save(order);
        }
    }

    private void refreshAllocatedPurchaseOrderStatuses(BusinessPayment payment) {
        for (PaymentAllocation pa : allocationRepository.findByBusinessPaymentIdOrderByIdAsc(payment.getId())) {
            if (pa.getPurchaseOrder() == null) continue;
            PurchaseOrder po = purchaseOrderRepository.findByIdForUpdate(pa.getPurchaseOrder().getId()).orElse(null);
            if (po == null) continue;
            BigDecimal paid = allocationRepository.sumConfirmedAllocatedForPurchaseOrder(po.getId());
            if (paid.compareTo(po.getGrandTotal()) >= 0) {
                po.setPaymentStatus(PaymentStatus.PAID);
            } else if (paid.compareTo(BigDecimal.ZERO) > 0) {
                po.setPaymentStatus(PaymentStatus.PARTIALLY_PAID);
            } else {
                po.setPaymentStatus(PaymentStatus.PENDING);
            }
            purchaseOrderRepository.save(po);
        }
    }

    private FinanceDtos.BusinessPaymentDto toDto(BusinessPayment p, List<PaymentAllocation> allocations) {
        return FinanceDtos.BusinessPaymentDto.builder()
                .id(p.getId())
                .paymentReference(p.getPaymentReference())
                .partyType(p.getPartyType())
                .customerId(p.getCustomer() != null ? p.getCustomer().getId() : null)
                .customerName(p.getCustomer() != null ? p.getCustomer().getFullName() : null)
                .supplierId(p.getSupplier() != null ? p.getSupplier().getId() : null)
                .supplierName(p.getSupplier() != null ? p.getSupplier().getSupplierName() : null)
                .paymentMethod(p.getPaymentMethod())
                .amount(p.getAmount())
                .allocatedAmount(p.getAllocatedAmount())
                .paymentDate(p.getPaymentDate())
                .externalReference(p.getExternalReference())
                .verificationStatus(p.getVerificationStatus())
                .notes(p.getNotes())
                .recordedByName(p.getRecordedBy() != null ? p.getRecordedBy().getFullName() : null)
                .verifiedByName(p.getVerifiedBy() != null ? p.getVerifiedBy().getFullName() : null)
                .verifiedAt(p.getVerifiedAt())
                .reversalReason(p.getReversalReason())
                .createdAt(p.getCreatedAt())
                .allocations(allocations.stream().map(a -> FinanceDtos.PaymentAllocationDto.builder()
                        .id(a.getId())
                        .orderId(a.getOrder() != null ? a.getOrder().getId() : null)
                        .orderNumber(a.getOrder() != null ? a.getOrder().getOrderNumber() : null)
                        .purchaseOrderId(a.getPurchaseOrder() != null ? a.getPurchaseOrder().getId() : null)
                        .poNumber(a.getPurchaseOrder() != null ? a.getPurchaseOrder().getPoNumber() : null)
                        .goodsReceiptId(a.getGoodsReceipt() != null ? a.getGoodsReceipt().getId() : null)
                        .grnNumber(a.getGoodsReceipt() != null ? a.getGoodsReceipt().getGrnNumber() : null)
                        .allocatedAmount(a.getAllocatedAmount())
                        .build()).toList())
                .build();
    }
}
