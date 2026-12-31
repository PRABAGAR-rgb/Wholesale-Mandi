package com.freshbulk.controller;

import com.freshbulk.dto.ApiResponse;
import com.freshbulk.dto.checkout.OrderPlaceRequest;
import com.freshbulk.dto.common.PagedResponse;
import com.freshbulk.dto.order.OrderCancelRequest;
import com.freshbulk.dto.order.OrderDto;
import com.freshbulk.dto.order.OrderSummaryDto;
import com.freshbulk.dto.order.ReorderResultDto;
import com.freshbulk.enums.OrderStatus;
import com.freshbulk.security.SecurityUtils;
import com.freshbulk.service.CheckoutService;
import com.freshbulk.service.OrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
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

import java.time.Instant;

@RestController
@RequestMapping("/api/v1/orders")
@RequiredArgsConstructor
@PreAuthorize("hasRole('CUSTOMER')")
@Tag(name = "Customer Orders", description = "Wholesale order placement, history, tracking, cancellation, and reorder")
public class CustomerOrderController {

    private final CheckoutService checkoutService;
    private final OrderService orderService;

    @PostMapping
    @PreAuthorize("hasAuthority('PERM_PLACE_ORDERS')")
    @Operation(summary = "Place an idempotent Cash-on-Delivery wholesale order with atomic FEFO stock reservation")
    public ResponseEntity<ApiResponse<OrderDto>> placeOrder(
            @Valid @RequestBody OrderPlaceRequest request,
            HttpServletRequest httpRequest
    ) {
        OrderDto created = checkoutService.placeOrder(SecurityUtils.getCurrentUserId(), request, httpRequest);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Wholesale order placed successfully", created));
    }

    @GetMapping
    @PreAuthorize("hasAuthority('PERM_VIEW_OWN_ORDERS')")
    @Operation(summary = "List authenticated customer wholesale orders")
    public ResponseEntity<ApiResponse<PagedResponse<OrderSummaryDto>>> getMyOrders(
            @RequestParam(required = false) OrderStatus status,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant toDate,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Customer orders retrieved",
                orderService.getCustomerOrders(SecurityUtils.getCurrentUserId(), status, search, fromDate, toDate, page, size)
        ));
    }

    @GetMapping("/{orderNumber}")
    @PreAuthorize("hasAuthority('PERM_VIEW_OWN_ORDERS')")
    @Operation(summary = "Get full wholesale order details and customer-visible timeline")
    public ResponseEntity<ApiResponse<OrderDto>> getOrderDetails(@PathVariable String orderNumber) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Order details retrieved",
                orderService.getCustomerOrderDetails(SecurityUtils.getCurrentUserId(), orderNumber)
        ));
    }

    @PostMapping("/{orderNumber}/cancel")
    @PreAuthorize("hasAuthority('PERM_CANCEL_OWN_ORDERS')")
    @Operation(summary = "Cancel customer order prior to dispatch and release reserved inventory")
    public ResponseEntity<ApiResponse<OrderDto>> cancelOrder(
            @PathVariable String orderNumber,
            @Valid @RequestBody OrderCancelRequest request,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Order cancelled and inventory released",
                orderService.cancelOrderByCustomer(SecurityUtils.getCurrentUserId(), orderNumber, request, httpRequest)
        ));
    }

    @PostMapping("/{orderNumber}/reorder")
    @PreAuthorize("hasAuthority('PERM_PLACE_ORDERS')")
    @Operation(summary = "Revalidate historical items against current pricing/stock and add to cart")
    public ResponseEntity<ApiResponse<ReorderResultDto>> reorder(@PathVariable String orderNumber) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Order items revalidated and added to cart",
                orderService.reorderToCart(SecurityUtils.getCurrentUserId(), orderNumber)
        ));
    }
}
