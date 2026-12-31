package com.freshbulk.controller;

import com.freshbulk.dto.ApiResponse;
import com.freshbulk.dto.common.PagedResponse;
import com.freshbulk.dto.phase8.TaxAndInvoiceDtos;
import com.freshbulk.enums.DocumentType;
import com.freshbulk.security.SecurityUtils;
import com.freshbulk.service.InvoiceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "Invoices & Credit Notes", description = "GST Tax Invoices, Bills of Supply, PDF generation, and Credit Notes")
public class InvoiceController {

    private final InvoiceService invoiceService;

    @GetMapping("/invoices/my")
    @PreAuthorize("hasRole('CUSTOMER') and hasAuthority('PERM_VIEW_OWN_ORDERS')")
    @Operation(summary = "List authenticated customer invoices")
    public ResponseEntity<ApiResponse<PagedResponse<TaxAndInvoiceDtos.InvoiceDto>>> myInvoices(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                invoiceService.getCustomerInvoices(SecurityUtils.getCurrentUserId(), page, size)
        ));
    }

    @GetMapping("/invoices/{id}")
    @PreAuthorize("(hasRole('CUSTOMER') and hasAuthority('PERM_VIEW_OWN_ORDERS')) or hasAnyRole('ADMIN','SUPER_ADMIN')")
    @Operation(summary = "Get invoice details by invoice ID")
    public ResponseEntity<ApiResponse<TaxAndInvoiceDtos.InvoiceDto>> getInvoice(@PathVariable Long id) {
        boolean isAdmin = SecurityUtils.hasAnyRole("ADMIN", "SUPER_ADMIN");
        return ResponseEntity.ok(ApiResponse.ok(
                invoiceService.getInvoiceById(id, SecurityUtils.getCurrentUserId(), isAdmin)
        ));
    }

    @GetMapping("/orders/{orderId}/invoice")
    @PreAuthorize("(hasRole('CUSTOMER') and hasAuthority('PERM_VIEW_OWN_ORDERS')) or hasAnyRole('ADMIN','SUPER_ADMIN')")
    @Operation(summary = "Get or generate invoice for an order")
    public ResponseEntity<ApiResponse<TaxAndInvoiceDtos.InvoiceDto>> getByOrder(@PathVariable Long orderId) {
        boolean isAdmin = SecurityUtils.hasAnyRole("ADMIN", "SUPER_ADMIN");
        return ResponseEntity.ok(ApiResponse.ok(
                invoiceService.getOrGenerateByOrderId(orderId, SecurityUtils.getCurrentUserId(), isAdmin)
        ));
    }

    @GetMapping("/invoices/{id}/download")
    @PreAuthorize("(hasRole('CUSTOMER') and hasAuthority('PERM_VIEW_OWN_ORDERS')) or hasAnyRole('ADMIN','SUPER_ADMIN')")
    @Operation(summary = "Download official A4 invoice PDF")
    public ResponseEntity<byte[]> downloadPdf(@PathVariable Long id) {
        boolean isAdmin = SecurityUtils.hasAnyRole("ADMIN", "SUPER_ADMIN");
        TaxAndInvoiceDtos.InvoiceDto meta = invoiceService.getInvoiceById(id, SecurityUtils.getCurrentUserId(), isAdmin);
        byte[] pdf = invoiceService.renderInvoicePdf(id, SecurityUtils.getCurrentUserId(), isAdmin);
        String safeFile = meta.getInvoiceNumber().replaceAll("[^A-Za-z0-9._-]", "_") + ".pdf";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + safeFile + "\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }

    @PostMapping("/invoices/{id}/email")
    @PreAuthorize("(hasRole('CUSTOMER') and hasAuthority('PERM_VIEW_OWN_ORDERS')) or hasAnyRole('ADMIN','SUPER_ADMIN')")
    @Operation(summary = "Email official PDF invoice to customer")
    public ResponseEntity<ApiResponse<Void>> emailInvoice(@PathVariable Long id, HttpServletRequest httpRequest) {
        boolean isAdmin = SecurityUtils.hasAnyRole("ADMIN", "SUPER_ADMIN");
        invoiceService.sendInvoiceByEmail(id, SecurityUtils.getCurrentUserId(), isAdmin, httpRequest);
        return ResponseEntity.ok(ApiResponse.ok("Invoice email processed successfully", null));
    }

    @GetMapping("/invoices/credit-notes/my")
    @PreAuthorize("hasRole('CUSTOMER') and hasAuthority('PERM_VIEW_OWN_ORDERS')")
    @Operation(summary = "List credit notes issued to the authenticated customer")
    public ResponseEntity<ApiResponse<List<TaxAndInvoiceDtos.CreditNoteDto>>> myCreditNotes() {
        return ResponseEntity.ok(ApiResponse.ok(
                invoiceService.getCustomerCreditNotes(SecurityUtils.getCurrentUserId())
        ));
    }

    @GetMapping("/admin/invoices")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN') and hasAuthority('PERM_MANAGE_INVOICES')")
    @Operation(summary = "Search and filter all platform invoices")
    public ResponseEntity<ApiResponse<PagedResponse<TaxAndInvoiceDtos.InvoiceDto>>> adminSearchInvoices(
            @RequestParam(required = false) Long customerId,
            @RequestParam(required = false) DocumentType documentType,
            @RequestParam(required = false) String paymentStatus,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                invoiceService.searchAdminInvoices(customerId, documentType, paymentStatus, fromDate, toDate, search, page, size)
        ));
    }

    @PostMapping("/admin/invoices/generate/{orderId}")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN') and hasAuthority('PERM_MANAGE_INVOICES')")
    @Operation(summary = "Explicitly generate an invoice for an order")
    public ResponseEntity<ApiResponse<TaxAndInvoiceDtos.InvoiceDto>> adminGenerateForOrder(
            @PathVariable Long orderId,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(
                        "Invoice ready",
                        invoiceService.generateOrGetInvoiceForOrder(orderId, SecurityUtils.getCurrentUserId(), httpRequest)
                ));
    }

    @PostMapping("/admin/invoices/{id}/credit-notes")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN') and hasAuthority('PERM_MANAGE_INVOICES')")
    @Operation(summary = "Issue a credit note against an existing invoice")
    public ResponseEntity<ApiResponse<TaxAndInvoiceDtos.CreditNoteDto>> createCreditNote(
            @PathVariable Long id,
            @Valid @RequestBody TaxAndInvoiceDtos.CreateCreditNoteRequest req,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(
                        "Credit note issued successfully",
                        invoiceService.issueManualCreditNote(id, req, SecurityUtils.getCurrentUserId(), httpRequest)
                ));
    }

    @GetMapping("/admin/invoices/credit-notes")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN') and hasAuthority('PERM_MANAGE_INVOICES')")
    @Operation(summary = "List all credit notes")
    public ResponseEntity<ApiResponse<PagedResponse<TaxAndInvoiceDtos.CreditNoteDto>>> adminCreditNotes(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(ApiResponse.ok(invoiceService.listCreditNotes(page, size)));
    }
}
