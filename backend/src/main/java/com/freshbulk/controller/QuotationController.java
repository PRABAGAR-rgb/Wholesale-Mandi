package com.freshbulk.controller;

import com.freshbulk.dto.ApiResponse;
import com.freshbulk.dto.common.PagedResponse;
import com.freshbulk.dto.erp.QuotationDtos;
import com.freshbulk.dto.order.OrderDto;
import com.freshbulk.enums.QuotationStatus;
import com.freshbulk.security.SecurityUtils;
import com.freshbulk.service.QuotationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "Quotations", description = "Customer Request for Quotation (RFQ) and Admin quote negotiation endpoints")
public class QuotationController {

    private final QuotationService quotationService;

    // ==================== CUSTOMER ENDPOINTS ====================

    @PostMapping("/quotations")
    @PreAuthorize("hasRole('CUSTOMER') and hasAuthority('PERM_REQUEST_QUOTATION')")
    @Operation(summary = "Submit a bulk wholesale quotation request")
    public ResponseEntity<ApiResponse<QuotationDtos.QuotationDto>> createQuotation(
            @Valid @RequestBody QuotationDtos.CreateQuotationRequest request,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(
                        "Quotation request submitted",
                        quotationService.createQuotationRequest(SecurityUtils.getCurrentUserId(), request, httpRequest)
                ));
    }

    @GetMapping("/quotations/my")
    @PreAuthorize("hasRole('CUSTOMER') and hasAuthority('PERM_REQUEST_QUOTATION')")
    public ResponseEntity<ApiResponse<PagedResponse<QuotationDtos.QuotationDto>>> myQuotations(
            @RequestParam(required = false) QuotationStatus status,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "My quotations retrieved",
                quotationService.searchQuotations(SecurityUtils.getCurrentUserId(), status, search, false, page, size)
        ));
    }

    @GetMapping("/quotations/{id}")
    @PreAuthorize("hasRole('CUSTOMER') and hasAuthority('PERM_REQUEST_QUOTATION')")
    public ResponseEntity<ApiResponse<QuotationDtos.QuotationDto>> getCustomerQuotation(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Quotation retrieved",
                quotationService.getQuotationDetails(id, SecurityUtils.getCurrentUserId(), false)
        ));
    }

    @PostMapping("/quotations/{id}/accept")
    @PreAuthorize("hasRole('CUSTOMER') and hasAuthority('PERM_REQUEST_QUOTATION')")
    public ResponseEntity<ApiResponse<QuotationDtos.QuotationDto>> acceptQuotation(
            @PathVariable Long id,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Quotation accepted",
                quotationService.acceptQuotation(id, SecurityUtils.getCurrentUserId(), httpRequest)
        ));
    }

    @PostMapping("/quotations/{id}/reject")
    @PreAuthorize("hasRole('CUSTOMER') and hasAuthority('PERM_REQUEST_QUOTATION')")
    public ResponseEntity<ApiResponse<QuotationDtos.QuotationDto>> customerRejectQuotation(
            @PathVariable Long id,
            @RequestBody(required = false) QuotationDtos.CustomerActionRequest request,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Quotation rejected",
                quotationService.rejectQuotation(id, request, SecurityUtils.getCurrentUserId(), false, httpRequest)
        ));
    }

    @PostMapping("/quotations/{id}/request-revision")
    @PreAuthorize("hasRole('CUSTOMER') and hasAuthority('PERM_REQUEST_QUOTATION')")
    public ResponseEntity<ApiResponse<QuotationDtos.QuotationDto>> requestRevision(
            @PathVariable Long id,
            @RequestBody(required = false) QuotationDtos.CustomerActionRequest request,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Revision requested",
                quotationService.requestRevisionByCustomer(id, request, SecurityUtils.getCurrentUserId(), httpRequest)
        ));
    }

    @PostMapping("/quotations/{id}/convert-to-order")
    @PreAuthorize("hasRole('CUSTOMER') and hasAuthority('PERM_PLACE_ORDERS')")
    public ResponseEntity<ApiResponse<OrderDto>> convertToOrder(
            @PathVariable Long id,
            @Valid @RequestBody QuotationDtos.ConvertQuotationToOrderRequest request,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(
                        "Quotation converted to wholesale order",
                        quotationService.convertToOrder(id, request, SecurityUtils.getCurrentUserId(), httpRequest)
                ));
    }

    // ==================== ADMIN ENDPOINTS ====================

    @GetMapping("/admin/quotations")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN') and hasAuthority('PERM_MANAGE_QUOTATIONS')")
    public ResponseEntity<ApiResponse<PagedResponse<QuotationDtos.QuotationDto>>> listAdminQuotations(
            @RequestParam(required = false) Long customerId,
            @RequestParam(required = false) QuotationStatus status,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Quotations retrieved",
                quotationService.searchQuotations(customerId, status, search, true, page, size)
        ));
    }

    @GetMapping("/admin/quotations/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN') and hasAuthority('PERM_MANAGE_QUOTATIONS')")
    public ResponseEntity<ApiResponse<QuotationDtos.QuotationDto>> getAdminQuotation(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Quotation retrieved",
                quotationService.getQuotationDetails(id, null, true)
        ));
    }

    @PostMapping("/admin/quotations/{id}/respond")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN') and hasAuthority('PERM_MANAGE_QUOTATIONS')")
    public ResponseEntity<ApiResponse<QuotationDtos.QuotationDto>> respondQuotation(
            @PathVariable Long id,
            @Valid @RequestBody QuotationDtos.AdminQuotationRespondRequest request,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Quotation sent to customer",
                quotationService.respondOrReviseQuotation(id, request, false, SecurityUtils.getCurrentUserId(), httpRequest)
        ));
    }

    @PostMapping("/admin/quotations/{id}/revise")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN') and hasAuthority('PERM_MANAGE_QUOTATIONS')")
    public ResponseEntity<ApiResponse<QuotationDtos.QuotationDto>> reviseQuotation(
            @PathVariable Long id,
            @Valid @RequestBody QuotationDtos.AdminQuotationRespondRequest request,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Quotation revision sent to customer",
                quotationService.respondOrReviseQuotation(id, request, true, SecurityUtils.getCurrentUserId(), httpRequest)
        ));
    }

    @PostMapping("/admin/quotations/{id}/reject")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN') and hasAuthority('PERM_MANAGE_QUOTATIONS')")
    public ResponseEntity<ApiResponse<QuotationDtos.QuotationDto>> adminRejectQuotation(
            @PathVariable Long id,
            @RequestBody(required = false) QuotationDtos.CustomerActionRequest request,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Quotation rejected",
                quotationService.rejectQuotation(id, request, SecurityUtils.getCurrentUserId(), true, httpRequest)
        ));
    }
}
