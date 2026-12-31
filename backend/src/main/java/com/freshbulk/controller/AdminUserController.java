package com.freshbulk.controller;

import com.freshbulk.dto.ApiResponse;
import com.freshbulk.dto.admin.AdminUserDto;
import com.freshbulk.dto.admin.ApprovalDecisionRequest;
import com.freshbulk.dto.admin.DeliveryPartnerApplicationDto;
import com.freshbulk.dto.admin.SupplierApplicationDto;
import com.freshbulk.dto.admin.UpdateAccountStatusRequest;
import com.freshbulk.enums.AccountStatus;
import com.freshbulk.enums.RoleName;
import com.freshbulk.security.SecurityUtils;
import com.freshbulk.service.AdminUserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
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
@RequestMapping("/api/v1/admin")
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
@RequiredArgsConstructor
@Tag(name = "Admin User Management", description = "User moderation and supplier/delivery approvals")
public class AdminUserController {

    private final AdminUserService adminUserService;

    @GetMapping("/users")
    @Operation(summary = "List and filter users")
    public ResponseEntity<ApiResponse<Page<AdminUserDto>>> listUsers(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) AccountStatus accountStatus,
            @RequestParam(required = false) RoleName role,
            @PageableDefault(size = 20) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Users retrieved",
                adminUserService.listUsers(search, accountStatus, role, pageable)
        ));
    }

    @GetMapping("/users/{id}")
    @Operation(summary = "Get user details by ID")
    public ResponseEntity<ApiResponse<AdminUserDto>> getUser(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok("User retrieved", adminUserService.getUserById(id)));
    }

    @PatchMapping("/users/{id}/status")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN') and hasAuthority('PERM_MANAGE_USERS')")
    @Operation(summary = "Update user account status (suspend, block, reactivate)")
    public ResponseEntity<ApiResponse<AdminUserDto>> updateUserStatus(
            @PathVariable Long id,
            @Valid @RequestBody UpdateAccountStatusRequest requestDto,
            HttpServletRequest request
    ) {
        var current = SecurityUtils.getCurrentUser();
        boolean isSuperAdmin = current.getRoles().contains(RoleName.SUPER_ADMIN);
        AdminUserDto updated = adminUserService.updateUserStatus(
                id, requestDto, current.getId(), isSuperAdmin, request);
        return ResponseEntity.ok(ApiResponse.ok("User status updated", updated));
    }

    @GetMapping("/suppliers/pending")
    @Operation(summary = "List pending supplier applications")
    public ResponseEntity<ApiResponse<Page<SupplierApplicationDto>>> getPendingSuppliers(
            @PageableDefault(size = 20) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Pending suppliers retrieved",
                adminUserService.getPendingSuppliers(pageable)
        ));
    }

    @PatchMapping("/suppliers/{id}/approve")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN') and hasAuthority('PERM_APPROVE_SUPPLIERS')")
    @Operation(summary = "Approve a supplier application")
    public ResponseEntity<ApiResponse<SupplierApplicationDto>> approveSupplier(
            @PathVariable Long id,
            @RequestBody(required = false) ApprovalDecisionRequest requestDto,
            HttpServletRequest request
    ) {
        SupplierApplicationDto dto = adminUserService.approveSupplier(
                id, requestDto, SecurityUtils.getCurrentUserId(), request);
        return ResponseEntity.ok(ApiResponse.ok("Supplier approved", dto));
    }

    @PatchMapping("/suppliers/{id}/reject")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN') and hasAuthority('PERM_APPROVE_SUPPLIERS')")
    @Operation(summary = "Reject a supplier application with reason")
    public ResponseEntity<ApiResponse<SupplierApplicationDto>> rejectSupplier(
            @PathVariable Long id,
            @Valid @RequestBody ApprovalDecisionRequest requestDto,
            HttpServletRequest request
    ) {
        SupplierApplicationDto dto = adminUserService.rejectSupplier(
                id, requestDto, SecurityUtils.getCurrentUserId(), request);
        return ResponseEntity.ok(ApiResponse.ok("Supplier rejected", dto));
    }

    @GetMapping("/delivery-partners/pending")
    @Operation(summary = "List pending delivery partner applications")
    public ResponseEntity<ApiResponse<Page<DeliveryPartnerApplicationDto>>> getPendingDeliveryPartners(
            @PageableDefault(size = 20) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Pending delivery partners retrieved",
                adminUserService.getPendingDeliveryPartners(pageable)
        ));
    }

    @PatchMapping("/delivery-partners/{id}/approve")
    @Operation(summary = "Approve a delivery partner application")
    public ResponseEntity<ApiResponse<DeliveryPartnerApplicationDto>> approveDeliveryPartner(
            @PathVariable Long id,
            @RequestBody(required = false) ApprovalDecisionRequest requestDto,
            HttpServletRequest request
    ) {
        DeliveryPartnerApplicationDto dto = adminUserService.approveDeliveryPartner(
                id, requestDto, SecurityUtils.getCurrentUserId(), request);
        return ResponseEntity.ok(ApiResponse.ok("Delivery partner approved", dto));
    }

    @PatchMapping("/delivery-partners/{id}/reject")
    @Operation(summary = "Reject a delivery partner application with reason")
    public ResponseEntity<ApiResponse<DeliveryPartnerApplicationDto>> rejectDeliveryPartner(
            @PathVariable Long id,
            @Valid @RequestBody ApprovalDecisionRequest requestDto,
            HttpServletRequest request
    ) {
        DeliveryPartnerApplicationDto dto = adminUserService.rejectDeliveryPartner(
                id, requestDto, SecurityUtils.getCurrentUserId(), request);
        return ResponseEntity.ok(ApiResponse.ok("Delivery partner rejected", dto));
    }
}
