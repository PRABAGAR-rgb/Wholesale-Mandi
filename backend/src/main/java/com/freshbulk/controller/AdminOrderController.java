package com.freshbulk.controller;

import com.freshbulk.dto.ApiResponse;
import com.freshbulk.dto.common.PagedResponse;
import com.freshbulk.dto.delivery.DeliverySlotDto;
import com.freshbulk.dto.delivery.DeliverySlotRequest;
import com.freshbulk.dto.delivery.DeliveryZoneDto;
import com.freshbulk.dto.delivery.DeliveryZoneRequest;
import com.freshbulk.dto.erp.ReturnAndOrderExtDtos;
import com.freshbulk.dto.order.CodPaymentStatusRequest;
import com.freshbulk.dto.order.OrderDto;
import com.freshbulk.dto.order.OrderReportDto;
import com.freshbulk.dto.order.OrderStatusUpdateRequest;
import com.freshbulk.dto.order.OrderSummaryDto;
import com.freshbulk.enums.DeliveryMethod;
import com.freshbulk.enums.OrderPriority;
import com.freshbulk.enums.OrderStatus;
import com.freshbulk.enums.PaymentStatus;
import com.freshbulk.security.SecurityUtils;
import com.freshbulk.service.DeliveryServiceabilityService;
import com.freshbulk.service.OrderReportService;
import com.freshbulk.service.OrderService;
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
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/admin")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
@Tag(name = "Admin Order & Zone Management", description = "Admin platform order operations, COD tracking, reports, and delivery zones")
public class AdminOrderController {

    private final OrderService orderService;
    private final OrderReportService orderReportService;
    private final DeliveryServiceabilityService deliveryServiceabilityService;

    @GetMapping("/orders")
    @PreAuthorize("hasAuthority('PERM_MANAGE_ORDERS')")
    @Operation(summary = "Search and paginate all wholesale orders with customer, supplier, priority, and delay filters")
    public ResponseEntity<ApiResponse<PagedResponse<OrderSummaryDto>>> searchOrders(
            @RequestParam(required = false) OrderStatus status,
            @RequestParam(required = false) PaymentStatus paymentStatus,
            @RequestParam(required = false) DeliveryMethod deliveryMethod,
            @RequestParam(required = false) Long customerId,
            @RequestParam(required = false) Long supplierId,
            @RequestParam(required = false) OrderPriority priority,
            @RequestParam(required = false) Boolean issueFlag,
            @RequestParam(defaultValue = "false") boolean delayedOnly,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant toDate,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Platform orders retrieved",
                orderService.searchAdminOrdersAdvanced(
                        status, paymentStatus, deliveryMethod, customerId, supplierId, priority,
                        issueFlag, delayedOnly, search, fromDate, toDate, page, size)
        ));
    }

    @PatchMapping("/orders/{id}/metadata")
    @PreAuthorize("hasAuthority('PERM_MANAGE_ORDERS')")
    @Operation(summary = "Update order priority, fulfillment deadline, internal notes, or issue tracking")
    public ResponseEntity<ApiResponse<OrderDto>> updateOrderMetadata(
            @PathVariable Long id,
            @Valid @RequestBody ReturnAndOrderExtDtos.AdminOrderExtUpdateRequest request,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Order operational details updated",
                orderService.updateAdminOrderMetadata(id, request, SecurityUtils.getCurrentUserId(), httpRequest)
        ));
    }

    @PostMapping("/orders/bulk-status")
    @PreAuthorize("hasAuthority('PERM_MANAGE_ORDERS')")
    @Operation(summary = "Perform bulk order status transitions validating reservations")
    public ResponseEntity<ApiResponse<List<OrderDto>>> bulkUpdateOrderStatus(
            @Valid @RequestBody ReturnAndOrderExtDtos.BulkOrderActionRequest request,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Bulk order action completed",
                orderService.bulkUpdateOrderStatus(request, SecurityUtils.getCurrentUserId(), httpRequest)
        ));
    }

    @GetMapping("/orders/export")
    @PreAuthorize("hasAuthority('PERM_MANAGE_ORDERS') and hasAuthority('PERM_EXPORT_BUSINESS_REPORTS')")
    @Operation(summary = "Export filtered orders to formula-safe CSV")
    public ResponseEntity<byte[]> exportFilteredOrdersCsv(
            @RequestParam(required = false) OrderStatus status,
            @RequestParam(required = false) PaymentStatus paymentStatus,
            @RequestParam(required = false) DeliveryMethod deliveryMethod,
            @RequestParam(required = false) Long customerId,
            @RequestParam(required = false) Long supplierId,
            @RequestParam(required = false) OrderPriority priority,
            @RequestParam(required = false) Boolean issueFlag,
            @RequestParam(defaultValue = "false") boolean delayedOnly,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant toDate
    ) {
        String csv = orderService.exportOrdersCsvAdvanced(
                status, paymentStatus, deliveryMethod, customerId, supplierId, priority,
                issueFlag, delayedOnly, search, fromDate, toDate);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=freshbulk-orders-filtered.csv")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(csv.getBytes(StandardCharsets.UTF_8));
    }

    @GetMapping("/orders/{id}")
    @PreAuthorize("hasAuthority('PERM_MANAGE_ORDERS')")
    @Operation(summary = "Get full administrative order details including internal history and supplier fulfillments")
    public ResponseEntity<ApiResponse<OrderDto>> getOrderDetails(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Order details retrieved",
                orderService.getAdminOrderDetails(id)
        ));
    }

    @PatchMapping("/orders/{id}/status")
    @PreAuthorize("hasAuthority('PERM_MANAGE_ORDERS')")
    @Operation(summary = "Transition order status cleanly across workflow states")
    public ResponseEntity<ApiResponse<OrderDto>> updateOrderStatus(
            @PathVariable Long id,
            @Valid @RequestBody OrderStatusUpdateRequest request,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Order status updated",
                orderService.updateOrderStatusByAdmin(id, request, SecurityUtils.getCurrentUserId(), httpRequest)
        ));
    }

    @PatchMapping("/orders/{id}/payment-status")
    @PreAuthorize("hasAuthority('PERM_MANAGE_ORDERS')")
    @Operation(summary = "Record Cash on Delivery payment collection status")
    public ResponseEntity<ApiResponse<OrderDto>> updateCodPaymentStatus(
            @PathVariable Long id,
            @Valid @RequestBody CodPaymentStatusRequest request,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Order payment status updated",
                orderService.updateCodPaymentStatus(id, request, SecurityUtils.getCurrentUserId(), httpRequest)
        ));
    }

    @GetMapping("/order-reports")
    @PreAuthorize("hasAuthority('PERM_VIEW_ORDER_REPORTS')")
    @Operation(summary = "Generate wholesale order KPIs, top vegetables, and supplier breakdown report")
    public ResponseEntity<ApiResponse<OrderReportDto>> getOrderReport(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant toDate
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Order report generated",
                orderReportService.generateReport(fromDate, toDate)
        ));
    }

    @GetMapping("/order-reports/export")
    @PreAuthorize("hasAuthority('PERM_VIEW_ORDER_REPORTS')")
    @Operation(summary = "Export wholesale orders report as CSV")
    public ResponseEntity<byte[]> exportOrderReportCsv(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant toDate
    ) {
        String csv = orderReportService.exportOrdersCsv(fromDate, toDate);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=freshbulk-orders-report.csv")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(csv.getBytes(StandardCharsets.UTF_8));
    }

    @GetMapping("/delivery-zones")
    @PreAuthorize("hasAuthority('PERM_MANAGE_DELIVERY_ZONES')")
    @Operation(summary = "List all configured delivery zones")
    public ResponseEntity<ApiResponse<List<DeliveryZoneDto>>> listAllZones() {
        return ResponseEntity.ok(ApiResponse.ok(
                "Delivery zones retrieved",
                deliveryServiceabilityService.listZones(true)
        ));
    }

    @PostMapping("/delivery-zones")
    @PreAuthorize("hasAuthority('PERM_MANAGE_DELIVERY_ZONES')")
    @Operation(summary = "Create a new serviceable delivery zone")
    public ResponseEntity<ApiResponse<DeliveryZoneDto>> createZone(@Valid @RequestBody DeliveryZoneRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Delivery zone created", deliveryServiceabilityService.createZone(request)));
    }

    @PutMapping("/delivery-zones/{id}")
    @PreAuthorize("hasAuthority('PERM_MANAGE_DELIVERY_ZONES')")
    @Operation(summary = "Update an existing delivery zone and serviceable PINs")
    public ResponseEntity<ApiResponse<DeliveryZoneDto>> updateZone(
            @PathVariable Long id,
            @Valid @RequestBody DeliveryZoneRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Delivery zone updated",
                deliveryServiceabilityService.updateZone(id, request)
        ));
    }

    @PatchMapping("/delivery-zones/{id}/status")
    @PreAuthorize("hasAuthority('PERM_MANAGE_DELIVERY_ZONES')")
    @Operation(summary = "Activate or deactivate a delivery zone")
    public ResponseEntity<ApiResponse<DeliveryZoneDto>> toggleZone(
            @PathVariable Long id,
            @RequestBody Map<String, Boolean> payload
    ) {
        boolean active = Boolean.TRUE.equals(payload.get("active"));
        return ResponseEntity.ok(ApiResponse.ok(
                "Delivery zone status updated",
                deliveryServiceabilityService.toggleZoneStatus(id, active)
        ));
    }

    @GetMapping("/delivery-zones/slots")
    @PreAuthorize("hasAuthority('PERM_MANAGE_DELIVERY_ZONES')")
    @Operation(summary = "List all configured delivery slots")
    public ResponseEntity<ApiResponse<List<DeliverySlotDto>>> listAllSlots() {
        return ResponseEntity.ok(ApiResponse.ok(
                "Delivery slots retrieved",
                deliveryServiceabilityService.listAllSlots()
        ));
    }

    @PostMapping("/delivery-zones/slots")
    @PreAuthorize("hasAuthority('PERM_MANAGE_DELIVERY_ZONES')")
    @Operation(summary = "Create a delivery time slot")
    public ResponseEntity<ApiResponse<DeliverySlotDto>> createSlot(@Valid @RequestBody DeliverySlotRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Delivery slot created", deliveryServiceabilityService.upsertSlot(null, request)));
    }

    @PutMapping("/delivery-zones/slots/{id}")
    @PreAuthorize("hasAuthority('PERM_MANAGE_DELIVERY_ZONES')")
    @Operation(summary = "Update a delivery time slot")
    public ResponseEntity<ApiResponse<DeliverySlotDto>> updateSlot(
            @PathVariable Long id,
            @Valid @RequestBody DeliverySlotRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Delivery slot updated",
                deliveryServiceabilityService.upsertSlot(id, request)
        ));
    }
}
