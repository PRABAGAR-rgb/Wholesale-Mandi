package com.freshbulk.controller;

import com.freshbulk.dto.ApiResponse;
import com.freshbulk.dto.admin.DashboardStatsDto;
import com.freshbulk.dto.profile.BusinessProfileDto;
import com.freshbulk.dto.user.UserProfileDto;
import com.freshbulk.enums.FulfillmentStatus;
import com.freshbulk.enums.OrderStatus;
import com.freshbulk.repository.AddressRepository;
import com.freshbulk.repository.OrderFulfillmentRepository;
import com.freshbulk.repository.OrderRepository;
import com.freshbulk.repository.ProductRepository;
import com.freshbulk.repository.SupplierProfileRepository;
import com.freshbulk.security.SecurityUtils;
import com.freshbulk.service.AdminUserService;
import com.freshbulk.service.NotificationService;
import com.freshbulk.service.ProfileService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "Dashboards", description = "Role-specific dashboard summary endpoints")
public class DashboardController {

    private final ProfileService profileService;
    private final AddressRepository addressRepository;
    private final NotificationService notificationService;
    private final AdminUserService adminUserService;
    private final SupplierProfileRepository supplierProfileRepository;
    private final ProductRepository productRepository;
    private final OrderRepository orderRepository;
    private final OrderFulfillmentRepository fulfillmentRepository;

    @GetMapping("/customer/dashboard")
    @PreAuthorize("hasRole('CUSTOMER')")
    @Operation(summary = "Customer dashboard summary")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getCustomerDashboard() {
        Long userId = SecurityUtils.getCurrentUserId();
        UserProfileDto profile = profileService.getPersonalProfile(userId);
        BusinessProfileDto business = profileService.getBusinessProfile(userId);

        long totalOrders = orderRepository.countByCustomerId(userId);
        long activeOrders = orderRepository.countByCustomerIdAndOrderStatusIn(
                userId,
                EnumSet.of(OrderStatus.PLACED, OrderStatus.PENDING, OrderStatus.CONFIRMED,
                        OrderStatus.PROCESSING, OrderStatus.PACKED, OrderStatus.READY_FOR_DISPATCH,
                        OrderStatus.DISPATCHED, OrderStatus.OUT_FOR_DELIVERY)
        );

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("user", profile);
        data.put("businessProfile", business);
        data.put("savedAddressCount", addressRepository.countByUserId(userId));
        data.put("unreadNotifications", notificationService.getUnreadCount(userId));
        data.put("totalOrdersCount", totalOrders);
        data.put("activeOrdersCount", activeOrders);
        return ResponseEntity.ok(ApiResponse.ok("Customer dashboard retrieved", data));
    }

    @GetMapping("/supplier/dashboard")
    @PreAuthorize("hasAuthority('ROLE_SUPPLIER_APPROVED')")
    @Operation(summary = "Approved supplier dashboard summary")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getSupplierDashboard() {
        Long userId = SecurityUtils.getCurrentUserId();
        UserProfileDto profile = profileService.getPersonalProfile(userId);
        BusinessProfileDto business = profileService.getBusinessProfile(userId);
        var supplierOpt = supplierProfileRepository.findByUserId(userId);
        long productCount = supplierOpt
                .map(sp -> (long) productRepository.findBySupplierId(sp.getId()).size())
                .orElse(0L);
        long pendingOrdersCount = supplierOpt
                .map(sp -> fulfillmentRepository.countBySupplierIdAndFulfillmentStatusIn(
                        sp.getId(),
                        EnumSet.of(FulfillmentStatus.PLACED, FulfillmentStatus.CONFIRMED,
                                FulfillmentStatus.PACKED, FulfillmentStatus.READY_FOR_DISPATCH)
                ))
                .orElse(0L);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("user", profile);
        data.put("supplierProfile", business);
        data.put("productCount", productCount);
        data.put("pendingOrdersCount", pendingOrdersCount);
        data.put("unreadNotifications", notificationService.getUnreadCount(userId));
        return ResponseEntity.ok(ApiResponse.ok("Supplier dashboard retrieved", data));
    }

    @GetMapping("/delivery/dashboard")
    @PreAuthorize("hasAuthority('ROLE_DELIVERY_APPROVED')")
    @Operation(summary = "Approved delivery partner dashboard summary")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getDeliveryDashboard() {
        Long userId = SecurityUtils.getCurrentUserId();
        UserProfileDto profile = profileService.getPersonalProfile(userId);
        BusinessProfileDto deliveryProfile = profileService.getBusinessProfile(userId);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("user", profile);
        data.put("deliveryProfile", deliveryProfile);
        data.put("unreadNotifications", notificationService.getUnreadCount(userId));
        return ResponseEntity.ok(ApiResponse.ok("Delivery partner dashboard retrieved", data));
    }

    @GetMapping("/admin/dashboard")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @Operation(summary = "Admin dashboard platform statistics")
    public ResponseEntity<ApiResponse<DashboardStatsDto>> getAdminDashboard() {
        return ResponseEntity.ok(ApiResponse.ok(
                "Admin dashboard statistics retrieved",
                adminUserService.getDashboardStats()
        ));
    }
}
