package com.freshbulk.entity;

import com.freshbulk.enums.DocumentType;
import com.freshbulk.enums.InvoiceStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(
        name = "invoices",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_invoices_order_id", columnNames = "order_id"),
                @UniqueConstraint(name = "uk_invoices_invoice_number", columnNames = "invoice_number")
        }
)
public class Invoice extends CreatedAtEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false, foreignKey = @ForeignKey(name = "fk_invoices_order"))
    private Order order;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "customer_id", foreignKey = @ForeignKey(name = "fk_invoices_customer"))
    private User customer;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "document_type", nullable = false, length = 30)
    private DocumentType documentType = DocumentType.BILL_OF_SUPPLY;

    @NotBlank
    @Size(max = 50)
    @Column(name = "invoice_number", nullable = false, length = 50)
    private String invoiceNumber;

    @NotBlank
    @Size(max = 16)
    @Column(name = "financial_year", nullable = false, length = 16)
    private String financialYear = "26-27";

    @NotNull
    @Column(name = "invoice_date", nullable = false)
    private LocalDate invoiceDate;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "invoice_status", nullable = false, length = 30)
    private InvoiceStatus invoiceStatus = InvoiceStatus.ISSUED;

    @Size(max = 100)
    @Column(name = "place_of_supply", length = 100)
    private String placeOfSupply;

    @Size(max = 20)
    @Column(name = "business_gstin", length = 20)
    private String businessGstin;

    @Size(max = 20)
    @Column(name = "customer_gstin", length = 20)
    private String customerGstin;

    @NotNull
    @DecimalMin(value = "0.00")
    @Column(name = "subtotal", nullable = false, precision = 15, scale = 2)
    private BigDecimal subtotal;

    @NotNull
    @DecimalMin(value = "0.00")
    @Column(name = "discount_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal discountAmount = new BigDecimal("0.00");

    @NotNull
    @DecimalMin(value = "0.00")
    @Column(name = "taxable_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal taxableAmount = new BigDecimal("0.00");

    @NotNull
    @DecimalMin(value = "0.00")
    @Column(name = "tax_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal taxAmount = new BigDecimal("0.00");

    @NotNull
    @Column(name = "cgst_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal cgstAmount = new BigDecimal("0.00");

    @NotNull
    @Column(name = "sgst_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal sgstAmount = new BigDecimal("0.00");

    @NotNull
    @Column(name = "igst_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal igstAmount = new BigDecimal("0.00");

    @NotNull
    @Column(name = "utgst_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal utgstAmount = new BigDecimal("0.00");

    @NotNull
    @Column(name = "delivery_charge", nullable = false, precision = 15, scale = 2)
    private BigDecimal deliveryCharge = new BigDecimal("0.00");

    @NotNull
    @DecimalMin(value = "0.00")
    @Column(name = "total_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal totalAmount;

    @Size(max = 30)
    @Column(name = "payment_method", length = 30)
    private String paymentMethod;

    @Size(max = 30)
    @Column(name = "payment_status", length = 30)
    private String paymentStatus;

    @NotBlank
    @Column(name = "billing_details_snapshot", nullable = false, columnDefinition = "TEXT")
    private String billingDetailsSnapshot;

    @Column(name = "terms_and_declarations", columnDefinition = "TEXT")
    private String termsAndDeclarations;

    @Size(max = 500)
    @Column(name = "invoice_file_url", length = 500)
    private String invoiceFileUrl;

    @Size(max = 500)
    @Column(name = "pdf_storage_path", length = 500)
    private String pdfStoragePath;

    @Column(name = "emailed_at")
    private Instant emailedAt;

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    @Size(max = 500)
    @Column(name = "cancellation_reason", length = 500)
    private String cancellationReason;

    @Version
    @Column(name = "version", nullable = false)
    private Long version = 0L;
}
