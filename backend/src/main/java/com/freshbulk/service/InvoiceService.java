package com.freshbulk.service;

import com.freshbulk.dto.common.PagedResponse;
import com.freshbulk.dto.phase8.TaxAndInvoiceDtos;
import com.freshbulk.entity.CreditNote;
import com.freshbulk.entity.CustomerProfile;
import com.freshbulk.entity.Invoice;
import com.freshbulk.entity.InvoiceItem;
import com.freshbulk.entity.InvoiceNumberSequence;
import com.freshbulk.entity.InvoiceNumberSequenceId;
import com.freshbulk.entity.Order;
import com.freshbulk.entity.OrderItem;
import com.freshbulk.entity.Refund;
import com.freshbulk.entity.TaxConfiguration;
import com.freshbulk.entity.User;
import com.freshbulk.enums.DocumentType;
import com.freshbulk.enums.EmailType;
import com.freshbulk.enums.InvoiceStatus;
import com.freshbulk.enums.NotificationType;
import com.freshbulk.enums.TaxClassification;
import com.freshbulk.exception.BadRequestException;
import com.freshbulk.exception.ForbiddenActionException;
import com.freshbulk.exception.ResourceNotFoundException;
import com.freshbulk.repository.CreditNoteRepository;
import com.freshbulk.repository.CustomerProfileRepository;
import com.freshbulk.repository.CustomerReturnRepository;
import com.freshbulk.repository.InvoiceItemRepository;
import com.freshbulk.repository.InvoiceNumberSequenceRepository;
import com.freshbulk.repository.InvoiceRepository;
import com.freshbulk.repository.OrderItemRepository;
import com.freshbulk.repository.OrderRepository;
import com.freshbulk.repository.RefundRepository;
import com.freshbulk.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Concurrency-safe GST invoice, Bill of Supply, Credit Note, and Apache PDFBox document lifecycle service.
 * Never fabricates GSTINs when unregistered; snapshots historical tax lines cleanly.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class InvoiceService {

    private final InvoiceRepository invoiceRepository;
    private final InvoiceItemRepository invoiceItemRepository;
    private final InvoiceNumberSequenceRepository sequenceRepository;
    private final CreditNoteRepository creditNoteRepository;
    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final CustomerProfileRepository customerProfileRepository;
    private final CustomerReturnRepository customerReturnRepository;
    private final RefundRepository refundRepository;
    private final UserRepository userRepository;
    private final TaxCalculationService taxCalculationService;
    private final InvoicePdfService invoicePdfService;
    private final EmailService emailService;
    private final EmailNotificationService emailNotificationService;
    private final NotificationService notificationService;
    private final ErpAuditService erpAuditService;

    @Transactional
    public TaxAndInvoiceDtos.InvoiceDto generateOrGetInvoiceForOrder(
            Long orderId,
            Long actorUserId,
            HttpServletRequest httpRequest
    ) {
        return invoiceRepository.findByOrderId(orderId)
                .map(existing -> toDto(existing, invoiceItemRepository.findByInvoiceIdOrderByIdAsc(existing.getId())))
                .orElseGet(() -> createInvoiceInternal(orderId, actorUserId, httpRequest));
    }

    @Transactional
    public Invoice ensureInvoiceEntityForOrder(Long orderId, Long actorUserId) {
        return invoiceRepository.findByOrderId(orderId)
                .orElseGet(() -> createInvoiceEntityInternal(orderId, actorUserId, null));
    }

    private TaxAndInvoiceDtos.InvoiceDto createInvoiceInternal(
            Long orderId,
            Long actorUserId,
            HttpServletRequest httpRequest
    ) {
        Invoice saved = createInvoiceEntityInternal(orderId, actorUserId, httpRequest);
        List<InvoiceItem> items = invoiceItemRepository.findByInvoiceIdOrderByIdAsc(saved.getId());
        return toDto(saved, items);
    }

    private Invoice createInvoiceEntityInternal(
            Long orderId,
            Long actorUserId,
            HttpServletRequest httpRequest
    ) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found: " + orderId));
        List<OrderItem> orderItems = orderItemRepository.findByOrderIdOrderByIdAsc(orderId);
        if (orderItems.isEmpty()) {
            throw new BadRequestException("Cannot generate an invoice for an order with no line items.");
        }

        TaxConfiguration cfg = taxCalculationService.getOrInitializeConfig();
        CustomerProfile cp = customerProfileRepository.findByUserId(order.getCustomer().getId()).orElse(null);

        boolean hasTaxable = orderItems.stream().anyMatch(i ->
                i.getTaxClassificationSnapshot() == TaxClassification.TAXABLE
                        || (i.getTaxAmount() != null && i.getTaxAmount().compareTo(BigDecimal.ZERO) > 0));
        boolean hasExempt = orderItems.stream().anyMatch(i ->
                i.getTaxClassificationSnapshot() != TaxClassification.TAXABLE
                        && (i.getTaxAmount() == null || i.getTaxAmount().compareTo(BigDecimal.ZERO) == 0));

        DocumentType docType;
        if (!cfg.isGstRegistered()) {
            docType = DocumentType.COMMERCIAL_INVOICE;
        } else if (hasTaxable && hasExempt) {
            docType = DocumentType.INVOICE_CUM_BILL_OF_SUPPLY;
        } else if (hasTaxable) {
            docType = DocumentType.TAX_INVOICE;
        } else {
            docType = DocumentType.BILL_OF_SUPPLY;
        }

        String prefix = StringUtils.hasText(cfg.getInvoicePrefix()) ? cfg.getInvoicePrefix().trim().toUpperCase() : "AWM";
        if (docType == DocumentType.BILL_OF_SUPPLY) {
            prefix = prefix + "-BOS";
        } else if (docType == DocumentType.INVOICE_CUM_BILL_OF_SUPPLY) {
            prefix = prefix + "-INV";
        }
        String fy = StringUtils.hasText(cfg.getFinancialYearCode()) ? cfg.getFinancialYearCode().trim() : "26-27";
        String invoiceNumber = allocateNextDocumentNumber(docType.name(), fy, prefix);

        Invoice invoice = new Invoice();
        invoice.setOrder(order);
        invoice.setCustomer(order.getCustomer());
        invoice.setDocumentType(docType);
        invoice.setInvoiceNumber(invoiceNumber);
        invoice.setFinancialYear(fy);
        invoice.setInvoiceDate(LocalDate.now());
        invoice.setInvoiceStatus(InvoiceStatus.ISSUED);
        invoice.setPlaceOfSupply(StringUtils.hasText(order.getPlaceOfSupply())
                ? order.getPlaceOfSupply()
                : cfg.getDefaultPlaceOfSupply());
        invoice.setBusinessGstin(cfg.isGstRegistered() ? cfg.getGstin() : null);
        invoice.setCustomerGstin(cp != null ? cp.getGstNumber() : null);
        invoice.setSubtotal(order.getSubtotal());
        invoice.setDiscountAmount(order.getDiscountAmount());
        invoice.setTaxableAmount(order.getTaxableSubtotal() != null ? order.getTaxableSubtotal() : order.getSubtotal());
        invoice.setCgstAmount(order.getCgstAmount() != null ? order.getCgstAmount() : BigDecimal.ZERO);
        invoice.setSgstAmount(order.getSgstAmount() != null ? order.getSgstAmount() : BigDecimal.ZERO);
        invoice.setIgstAmount(order.getIgstAmount() != null ? order.getIgstAmount() : BigDecimal.ZERO);
        invoice.setUtgstAmount(order.getUtgstAmount() != null ? order.getUtgstAmount() : BigDecimal.ZERO);
        invoice.setTaxAmount(order.getTaxAmount() != null ? order.getTaxAmount() : BigDecimal.ZERO);
        invoice.setDeliveryCharge(order.getDeliveryCharge() != null ? order.getDeliveryCharge() : BigDecimal.ZERO);
        invoice.setTotalAmount(order.getTotalAmount());
        invoice.setPaymentMethod(order.getPaymentMethod() != null ? order.getPaymentMethod().name() : null);
        invoice.setPaymentStatus(order.getPaymentStatus() != null ? order.getPaymentStatus().name() : null);
        invoice.setBillingDetailsSnapshot(order.getBillingAddressSnapshot());
        invoice.setTermsAndDeclarations(buildDocumentDeclaration(cfg, docType));

        invoice = invoiceRepository.save(invoice);

        List<InvoiceItem> items = new ArrayList<>();
        for (OrderItem oi : orderItems) {
            InvoiceItem ii = new InvoiceItem();
            ii.setInvoice(invoice);
            ii.setOrderItem(oi);
            ii.setProductName(oi.getProductNameSnapshot());
            ii.setHsnCode(oi.getHsnCodeSnapshot());
            ii.setTaxClassification(oi.getTaxClassificationSnapshot() != null
                    ? oi.getTaxClassificationSnapshot()
                    : TaxClassification.EXEMPT);
            ii.setQuantity(oi.getQuantity());
            ii.setUnit(oi.getUnit());
            ii.setUnitPrice(oi.getUnitPrice());
            ii.setDiscountAmount(oi.getDiscountAmount() != null ? oi.getDiscountAmount() : BigDecimal.ZERO);
            BigDecimal net = oi.getTotalPrice().subtract(ii.getDiscountAmount()).max(BigDecimal.ZERO);
            BigDecimal lineTax = oi.getTaxAmount() != null ? oi.getTaxAmount() : BigDecimal.ZERO;
            ii.setTaxableValue(net.subtract(lineTax).max(BigDecimal.ZERO));
            ii.setGstRate(oi.getTaxRate() != null ? oi.getTaxRate() : BigDecimal.ZERO);
            ii.setCgstAmount(oi.getCgstAmount() != null ? oi.getCgstAmount() : BigDecimal.ZERO);
            ii.setSgstAmount(oi.getSgstAmount() != null ? oi.getSgstAmount() : BigDecimal.ZERO);
            ii.setIgstAmount(oi.getIgstAmount() != null ? oi.getIgstAmount() : BigDecimal.ZERO);
            ii.setUtgstAmount(oi.getUtgstAmount() != null ? oi.getUtgstAmount() : BigDecimal.ZERO);
            ii.setLineTotal(oi.getTotalPrice());
            items.add(invoiceItemRepository.save(ii));
        }

        invoicePdfService.generateAndStoreInvoicePdf(
                invoice,
                items,
                cfg.getLegalBusinessName(),
                cfg.getRegisteredAddress(),
                null,
                null,
                order.getCustomer().getFullName(),
                cp != null ? cp.getBusinessName() : null,
                order.getBillingAddressSnapshot(),
                order.getDeliveryAddressSnapshot()
        );
        invoice = invoiceRepository.save(invoice);

        erpAuditService.record(
                actorUserId,
                "SYSTEM",
                "INVOICE_GENERATED",
                "INVOICE",
                invoice.getId(),
                null,
                Map.of("invoiceNumber", invoice.getInvoiceNumber(), "docType", docType.name(), "orderId", orderId),
                "Generated " + docType.name() + " for order " + order.getOrderNumber(),
                httpRequest
        );
        emailNotificationService.queueErpNotification(
                order.getCustomer(),
                EmailType.INVOICE_GENERATED,
                "INV-GEN-" + invoice.getId(),
                cfg.getTradeName() + " - " + invoice.getDocumentType().name().replace('_', ' ') + " " + invoice.getInvoiceNumber(),
                "Your billing document " + invoice.getInvoiceNumber() + " for order " + order.getOrderNumber() + " has been generated.",
                invoice.getInvoiceNumber(),
                invoice.getDocumentType().name(),
                "Total Amount: INR " + invoice.getTotalAmount() + " | Payment Status: " + invoice.getPaymentStatus(),
                "/customer/invoices/" + invoice.getId()
        );
        notificationService.notifyUser(
                order.getCustomer(),
                "Invoice Generated: " + invoice.getInvoiceNumber(),
                "Billing document " + invoice.getInvoiceNumber() + " for order " + order.getOrderNumber() + " is ready to view and download.",
                NotificationType.PAYMENT_UPDATE,
                "INVOICE",
                invoice.getId()
        );
        return invoice;
    }

    @Transactional(readOnly = true)
    public TaxAndInvoiceDtos.InvoiceDto getInvoiceById(Long invoiceId, Long requesterUserId, boolean isAdmin) {
        Invoice invoice = invoiceRepository.findById(invoiceId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found: " + invoiceId));
        enforceAccess(invoice, requesterUserId, isAdmin);
        return toDto(invoice, invoiceItemRepository.findByInvoiceIdOrderByIdAsc(invoiceId));
    }

    @Transactional
    public TaxAndInvoiceDtos.InvoiceDto getOrGenerateByOrderId(Long orderId, Long requesterUserId, boolean isAdmin) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found: " + orderId));
        if (!isAdmin && !order.getCustomer().getId().equals(requesterUserId)) {
            throw new ForbiddenActionException("You are not authorized to access this order's invoice.");
        }
        return generateOrGetInvoiceForOrder(orderId, requesterUserId, null);
    }

    @Transactional(readOnly = true)
    public PagedResponse<TaxAndInvoiceDtos.InvoiceDto> getCustomerInvoices(Long customerId, int page, int size) {
        Page<Invoice> p = invoiceRepository.findByCustomerIdOrderByCreatedAtDesc(customerId, PageRequest.of(page, size));
        return PagedResponse.from(p.map(i -> toDto(i, List.of())));
    }

    @Transactional(readOnly = true)
    public PagedResponse<TaxAndInvoiceDtos.InvoiceDto> searchAdminInvoices(
            Long customerId,
            DocumentType docType,
            String paymentStatus,
            LocalDate fromDate,
            LocalDate toDate,
            String search,
            int page,
            int size
    ) {
        Page<Invoice> p = invoiceRepository.searchInvoices(
                customerId,
                docType,
                StringUtils.hasText(paymentStatus) ? paymentStatus.trim().toUpperCase() : null,
                fromDate,
                toDate,
                StringUtils.hasText(search) ? search.trim() : null,
                PageRequest.of(page, size)
        );
        return PagedResponse.from(p.map(i -> toDto(i, List.of())));
    }

    @Transactional
    public byte[] renderInvoicePdf(Long invoiceId, Long requesterUserId, boolean isAdmin) {
        Invoice invoice = invoiceRepository.findById(invoiceId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found: " + invoiceId));
        enforceAccess(invoice, requesterUserId, isAdmin);
        TaxConfiguration cfg = taxCalculationService.getOrInitializeConfig();
        Order order = invoice.getOrder();
        CustomerProfile cp = customerProfileRepository.findByUserId(order.getCustomer().getId()).orElse(null);
        List<InvoiceItem> items = invoiceItemRepository.findByInvoiceIdOrderByIdAsc(invoiceId);
        // Sync latest payment status into snapshot view if order status evolved
        if (order.getPaymentStatus() != null && !order.getPaymentStatus().name().equals(invoice.getPaymentStatus())) {
            invoice.setPaymentStatus(order.getPaymentStatus().name());
            invoiceRepository.save(invoice);
        }
        return invoicePdfService.generateAndStoreInvoicePdf(
                invoice,
                items,
                cfg.getLegalBusinessName(),
                cfg.getRegisteredAddress(),
                null,
                null,
                order.getCustomer().getFullName(),
                cp != null ? cp.getBusinessName() : null,
                order.getBillingAddressSnapshot(),
                order.getDeliveryAddressSnapshot()
        );
    }

    @Transactional
    public void sendInvoiceByEmail(Long invoiceId, Long actorUserId, boolean isAdmin, HttpServletRequest httpRequest) {
        Invoice invoice = invoiceRepository.findById(invoiceId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found: " + invoiceId));
        enforceAccess(invoice, actorUserId, isAdmin);
        byte[] pdfBytes = renderInvoicePdf(invoiceId, actorUserId, isAdmin);
        TaxConfiguration cfg = taxCalculationService.getOrInitializeConfig();
        User customer = invoice.getOrder().getCustomer();

        String subject = cfg.getTradeName() + " - " + invoice.getInvoiceNumber() + " (Order " + invoice.getOrder().getOrderNumber() + ")";
        String html = "<div style=\"font-family:Inter,Arial,sans-serif;color:#1F2937\">"
                + "<h2 style=\"color:#166534\">" + cfg.getLegalBusinessName() + "</h2>"
                + "<p>Dear " + (customer.getFullName() != null ? customer.getFullName() : "Customer") + ",</p>"
                + "<p>Please find attached your official billing document <strong>" + invoice.getInvoiceNumber()
                + "</strong> for wholesale order <strong>" + invoice.getOrder().getOrderNumber() + "</strong>.</p>"
                + "<p><strong>Total Amount:</strong> INR " + invoice.getTotalAmount() + "<br/>"
                + "<strong>Payment Status:</strong> " + invoice.getPaymentStatus() + "</p>"
                + "<p>Thank you for doing wholesale business with Arun Wholesale Mandi.</p></div>";
        String filename = invoice.getInvoiceNumber().replaceAll("[^A-Za-z0-9._-]", "_") + ".pdf";

        try {
            emailService.sendEmailWithAttachment(
                    customer.getEmail(),
                    subject,
                    html,
                    "Attached invoice " + invoice.getInvoiceNumber() + " for order " + invoice.getOrder().getOrderNumber(),
                    filename,
                    pdfBytes,
                    "application/pdf"
            );
            invoice.setEmailedAt(Instant.now());
            invoiceRepository.save(invoice);
        } catch (RuntimeException ex) {
            log.warn("Direct invoice attachment email skipped or failed for {}: {}; queueing summary notification.", invoice.getInvoiceNumber(), ex.getMessage());
            emailNotificationService.queueErpNotification(
                    customer,
                    EmailType.INVOICE_EMAIL_REQUESTED,
                    "INV-EM-" + invoice.getId() + "-" + System.currentTimeMillis(),
                    subject,
                    "Your invoice " + invoice.getInvoiceNumber() + " is ready in your Arun Wholesale Mandi account.",
                    invoice.getInvoiceNumber(),
                    invoice.getPaymentStatus(),
                    "Amount: INR " + invoice.getTotalAmount(),
                    "/customer/invoices/" + invoice.getId()
            );
        }

        erpAuditService.record(
                actorUserId,
                isAdmin ? "ADMIN" : "CUSTOMER",
                "INVOICE_EMAILED",
                "INVOICE",
                invoice.getId(),
                null,
                Map.of("invoiceNumber", invoice.getInvoiceNumber(), "recipient", customer.getEmail()),
                "Sent invoice email for " + invoice.getInvoiceNumber(),
                httpRequest
        );
    }

    @Transactional
    public TaxAndInvoiceDtos.CreditNoteDto issueCreditNoteForRefund(Refund refund, Long actorUserId) {
        Invoice invoice = ensureInvoiceEntityForOrder(refund.getOrder().getId(), actorUserId);
        return saveCreditNote(
                invoice,
                refund.getOrder(),
                refund.getCustomer(),
                refund,
                refund.getCustomerReturn() != null ? refund.getCustomerReturn().getId() : null,
                refund.getAmount(),
                "Refund " + refund.getRefundNumber() + ": " + refund.getReason(),
                actorUserId
        );
    }

    @Transactional
    public TaxAndInvoiceDtos.CreditNoteDto issueManualCreditNote(
            Long invoiceId,
            TaxAndInvoiceDtos.CreateCreditNoteRequest req,
            Long actorUserId,
            HttpServletRequest httpRequest
    ) {
        Invoice invoice = invoiceRepository.findById(invoiceId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found: " + invoiceId));
        if (req.getAmount().compareTo(invoice.getTotalAmount()) > 0) {
            throw new BadRequestException("Credit note amount cannot exceed the original invoice total amount.");
        }
        Refund refund = req.getRefundId() != null ? refundRepository.findById(req.getRefundId()).orElse(null) : null;
        TaxAndInvoiceDtos.CreditNoteDto dto = saveCreditNote(
                invoice,
                invoice.getOrder(),
                invoice.getOrder().getCustomer(),
                refund,
                req.getCustomerReturnId(),
                req.getAmount(),
                req.getReason().trim(),
                actorUserId
        );
        erpAuditService.record(
                actorUserId,
                "ADMIN",
                "CREDIT_NOTE_ISSUED",
                "CREDIT_NOTE",
                dto.getId(),
                null,
                Map.of("creditNoteNumber", dto.getCreditNoteNumber(), "amount", dto.getTotalAmount()),
                req.getReason(),
                httpRequest
        );
        return dto;
    }

    @Transactional(readOnly = true)
    public PagedResponse<TaxAndInvoiceDtos.CreditNoteDto> listCreditNotes(int page, int size) {
        return PagedResponse.from(creditNoteRepository.findAllByOrderByCreatedAtDesc(PageRequest.of(page, size))
                .map(this::toCreditNoteDto));
    }

    @Transactional(readOnly = true)
    public List<TaxAndInvoiceDtos.CreditNoteDto> getCustomerCreditNotes(Long customerId) {
        return creditNoteRepository.findByCustomerIdOrderByCreatedAtDesc(customerId).stream()
                .map(this::toCreditNoteDto)
                .toList();
    }

    private TaxAndInvoiceDtos.CreditNoteDto saveCreditNote(
            Invoice invoice,
            Order order,
            User customer,
            Refund refund,
            Long customerReturnId,
            BigDecimal amount,
            String reason,
            Long actorUserId
    ) {
        TaxConfiguration cfg = taxCalculationService.getOrInitializeConfig();
        String fy = StringUtils.hasText(cfg.getFinancialYearCode()) ? cfg.getFinancialYearCode().trim() : "26-27";
        String cnNumber = allocateNextDocumentNumber(DocumentType.CREDIT_NOTE.name(), fy, "AWM-CN");

        // Proportionally allocate tax vs taxable portion if original invoice carried tax
        BigDecimal totalInv = invoice.getTotalAmount().compareTo(BigDecimal.ZERO) > 0 ? invoice.getTotalAmount() : BigDecimal.ONE;
        BigDecimal ratio = amount.divide(totalInv, 6, RoundingMode.HALF_UP).min(BigDecimal.ONE);
        BigDecimal cgst = invoice.getCgstAmount().multiply(ratio).setScale(2, RoundingMode.HALF_UP);
        BigDecimal sgst = invoice.getSgstAmount().multiply(ratio).setScale(2, RoundingMode.HALF_UP);
        BigDecimal igst = invoice.getIgstAmount().multiply(ratio).setScale(2, RoundingMode.HALF_UP);
        BigDecimal taxable = amount.subtract(cgst).subtract(sgst).subtract(igst).max(BigDecimal.ZERO);

        CreditNote cn = new CreditNote();
        cn.setCreditNoteNumber(cnNumber);
        cn.setInvoice(invoice);
        cn.setOrder(order);
        cn.setRefund(refund);
        if (customerReturnId != null) {
            cn.setCustomerReturn(customerReturnRepository.findById(customerReturnId).orElse(null));
        }
        cn.setCustomer(customer);
        cn.setIssueDate(LocalDate.now());
        cn.setTaxableAmount(taxable);
        cn.setCgstAmount(cgst);
        cn.setSgstAmount(sgst);
        cn.setIgstAmount(igst);
        cn.setTotalAmount(amount.setScale(2, RoundingMode.HALF_UP));
        cn.setReason(reason);
        cn.setStatus("ISSUED");
        cn.setCreatedBy(actorUserId != null ? userRepository.findById(actorUserId).orElse(null) : null);

        return toCreditNoteDto(creditNoteRepository.save(cn));
    }

    private String allocateNextDocumentNumber(String docTypeKey, String fy, String prefix) {
        InvoiceNumberSequence seq = sequenceRepository.findForUpdate(docTypeKey, fy).orElse(null);
        if (seq == null) {
            try {
                InvoiceNumberSequence fresh = new InvoiceNumberSequence();
                fresh.setDocumentType(docTypeKey);
                fresh.setFinancialYear(fy);
                fresh.setNextNumber(1L);
                sequenceRepository.saveAndFlush(fresh);
            } catch (DataIntegrityViolationException ignored) {
                // Concurrent transaction seeded it; lock below
            }
            seq = sequenceRepository.findForUpdate(docTypeKey, fy)
                    .orElseThrow(() -> new IllegalStateException("Failed to acquire invoice sequence lock"));
        }
        long current = seq.getNextNumber();
        seq.setNextNumber(current + 1L);
        sequenceRepository.save(seq);
        return prefix + "/" + fy + "/" + String.format("%06d", current);
    }

    private String buildDocumentDeclaration(TaxConfiguration cfg, DocumentType docType) {
        if (StringUtils.hasText(cfg.getDefaultDocumentTerms())) {
            return cfg.getDefaultDocumentTerms();
        }
        if (docType == DocumentType.BILL_OF_SUPPLY) {
            return "Fresh unprocessed vegetables are GST-exempt under Indian GST tariff rules. Subject to local mandi jurisdiction.";
        }
        if (docType == DocumentType.COMMERCIAL_INVOICE) {
            return "Wholesale supply bill issued by " + cfg.getLegalBusinessName() + " (GST unregistered business threshold).";
        }
        return "Goods supplied in wholesale condition. Perishable weight/quality variance must be reported within 12 hours.";
    }

    private void enforceAccess(Invoice invoice, Long requesterUserId, boolean isAdmin) {
        if (!isAdmin && !invoice.getOrder().getCustomer().getId().equals(requesterUserId)) {
            throw new ForbiddenActionException("You are not authorized to access this invoice.");
        }
    }

    public TaxAndInvoiceDtos.InvoiceDto toDto(Invoice i, List<InvoiceItem> items) {
        TaxConfiguration cfg = taxCalculationService.getOrInitializeConfig();
        CustomerProfile cp = customerProfileRepository.findByUserId(i.getOrder().getCustomer().getId()).orElse(null);
        return TaxAndInvoiceDtos.InvoiceDto.builder()
                .id(i.getId())
                .invoiceNumber(i.getInvoiceNumber())
                .documentType(i.getDocumentType())
                .financialYear(i.getFinancialYear())
                .invoiceDate(i.getInvoiceDate())
                .invoiceStatus(i.getInvoiceStatus())
                .orderId(i.getOrder().getId())
                .orderNumber(i.getOrder().getOrderNumber())
                .customerId(i.getOrder().getCustomer().getId())
                .customerName(i.getOrder().getCustomer().getFullName())
                .customerBusinessName(cp != null ? cp.getBusinessName() : null)
                .placeOfSupply(i.getPlaceOfSupply())
                .businessName(cfg.getLegalBusinessName())
                .businessAddress(cfg.getRegisteredAddress())
                .businessGstin(i.getBusinessGstin())
                .customerGstin(i.getCustomerGstin())
                .billingAddress(i.getOrder().getBillingAddressSnapshot())
                .deliveryAddress(i.getOrder().getDeliveryAddressSnapshot())
                .subtotal(i.getSubtotal())
                .discountAmount(i.getDiscountAmount())
                .taxableAmount(i.getTaxableAmount())
                .cgstAmount(i.getCgstAmount())
                .sgstAmount(i.getSgstAmount())
                .igstAmount(i.getIgstAmount())
                .utgstAmount(i.getUtgstAmount())
                .taxAmount(i.getTaxAmount())
                .deliveryCharge(i.getDeliveryCharge())
                .totalAmount(i.getTotalAmount())
                .paymentMethod(i.getPaymentMethod())
                .paymentStatus(i.getPaymentStatus())
                .termsAndDeclarations(i.getTermsAndDeclarations())
                .emailedAt(i.getEmailedAt())
                .createdAt(i.getCreatedAt())
                .items(items.stream().map(this::toItemDto).toList())
                .build();
    }

    private TaxAndInvoiceDtos.InvoiceItemDto toItemDto(InvoiceItem ii) {
        return TaxAndInvoiceDtos.InvoiceItemDto.builder()
                .id(ii.getId())
                .productName(ii.getProductName())
                .hsnCode(ii.getHsnCode())
                .taxClassification(ii.getTaxClassification())
                .quantity(ii.getQuantity())
                .unit(ii.getUnit())
                .unitPrice(ii.getUnitPrice())
                .discountAmount(ii.getDiscountAmount())
                .taxableValue(ii.getTaxableValue())
                .gstRate(ii.getGstRate())
                .cgstAmount(ii.getCgstAmount())
                .sgstAmount(ii.getSgstAmount())
                .igstAmount(ii.getIgstAmount())
                .utgstAmount(ii.getUtgstAmount())
                .lineTotal(ii.getLineTotal())
                .build();
    }

    private TaxAndInvoiceDtos.CreditNoteDto toCreditNoteDto(CreditNote cn) {
        return TaxAndInvoiceDtos.CreditNoteDto.builder()
                .id(cn.getId())
                .creditNoteNumber(cn.getCreditNoteNumber())
                .invoiceId(cn.getInvoice().getId())
                .invoiceNumber(cn.getInvoice().getInvoiceNumber())
                .orderId(cn.getOrder().getId())
                .orderNumber(cn.getOrder().getOrderNumber())
                .customerId(cn.getCustomer().getId())
                .customerName(cn.getCustomer().getFullName())
                .issueDate(cn.getIssueDate())
                .taxableAmount(cn.getTaxableAmount())
                .cgstAmount(cn.getCgstAmount())
                .sgstAmount(cn.getSgstAmount())
                .igstAmount(cn.getIgstAmount())
                .totalAmount(cn.getTotalAmount())
                .reason(cn.getReason())
                .status(cn.getStatus())
                .createdAt(cn.getCreatedAt())
                .build();
    }
}
