package com.freshbulk.controller;

import com.freshbulk.dto.ApiResponse;
import com.freshbulk.dto.common.PagedResponse;
import com.freshbulk.dto.order.OrderFulfillmentDto;
import com.freshbulk.entity.SupplierProfile;
import com.freshbulk.enums.FulfillmentStatus;
import com.freshbulk.exception.ForbiddenActionException;
import com.freshbulk.repository.SupplierProfileRepository;
import com.freshbulk.security.SecurityUtils;
import com.freshbulk.service.OrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/supplier/orders")
@RequiredArgsConstructor
@PreAuthorize("hasAuthority('ROLE_SUPPLIER_APPROVED') and hasAuthority('PERM_MANAGE_OWN_SUPPLIER_ORDERS')")
@Tag(name = "Supplier Orders", description = "Approved supplier wholesale order fulfillments")
public class SupplierOrderController {

    private final OrderService orderService;
    private final SupplierProfileRepository supplierProfileRepository;

    @GetMapping
    @Operation(summary = "List wholesale fulfillments assigned to authenticated supplier")
    public ResponseEntity<ApiResponse<PagedResponse<OrderFulfillmentDto>>> getSupplierOrders(
            @RequestParam(required = false) FulfillmentStatus status,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        Long supplierId = requireOwnSupplierId();
        return ResponseEntity.ok(ApiResponse.ok(
                "Supplier fulfillments retrieved",
                orderService.getSupplierOrders(supplierId, status, search, page, size)
        ));
    }

    @GetMapping("/{fulfillmentId}")
    @Operation(summary = "Get single supplier fulfillment details")
    public ResponseEntity<ApiResponse<OrderFulfillmentDto>> getFulfillmentDetails(@PathVariable Long fulfillmentId) {
        Long supplierId = requireOwnSupplierId();
        return ResponseEntity.ok(ApiResponse.ok(
                "Supplier fulfillment retrieved",
                orderService.getSupplierOrderDetails(supplierId, fulfillmentId)
        ));
    }

    @PatchMapping("/{fulfillmentId}/status")
    @Operation(summary = "Progress supplier fulfillment status (CONFIRMED, PACKED, READY_FOR_DISPATCH, DISPATCHED, or REJECTED)")
    public ResponseEntity<ApiResponse<OrderFulfillmentDto>> updateFulfillmentStatus(
            @PathVariable Long fulfillmentId,
            @Valid @RequestBody SupplierFulfillmentStatusRequest request,
            HttpServletRequest httpRequest
    ) {
        Long supplierId = requireOwnSupplierId();
        Long userId = SecurityUtils.getCurrentUserId();
        return ResponseEntity.ok(ApiResponse.ok(
                "Fulfillment status updated",
                orderService.updateSupplierFulfillmentStatus(
                        supplierId,
                        userId,
                        fulfillmentId,
                        request.getTargetStatus(),
                        request.getRemarks(),
                        httpRequest
                )
        ));
    }

    private Long requireOwnSupplierId() {
        Long userId = SecurityUtils.getCurrentUserId();
        SupplierProfile sp = supplierProfileRepository.findByUserId(userId)
                .orElseThrow(() -> new ForbiddenActionException("Approved supplier profile is required"));
        return sp.getId();
    }

    @Data
    public static class SupplierFulfillmentStatusRequest {
        @NotNull(message = "Target fulfillment status is required")
        private FulfillmentStatus targetStatus;

        @Size(max = 500)
        private String remarks;
    }
}
