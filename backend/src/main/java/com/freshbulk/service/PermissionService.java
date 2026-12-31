package com.freshbulk.service;

import com.freshbulk.entity.RolePermission;
import com.freshbulk.enums.AccountStatus;
import com.freshbulk.enums.PermissionName;
import com.freshbulk.enums.RoleName;
import com.freshbulk.repository.RolePermissionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Resolves database-backed granular permissions for roles and enforces approval/account gates.
 */
@Service
@RequiredArgsConstructor
public class PermissionService {

    private static final Map<RoleName, Set<PermissionName>> DEFAULT_ROLE_PERMISSIONS = buildDefaults();

    private final RolePermissionRepository rolePermissionRepository;

    @Transactional(readOnly = true)
    public Set<PermissionName> resolvePermissionsForUser(
            Collection<RoleName> roles,
            AccountStatus accountStatus,
            boolean supplierApproved,
            boolean deliveryPartnerApproved
    ) {
        if (roles == null || roles.isEmpty() || accountStatus != AccountStatus.ACTIVE) {
            return EnumSet.noneOf(PermissionName.class);
        }

        EnumSet<PermissionName> granted = EnumSet.noneOf(PermissionName.class);
        List<RolePermission> dbMappings = rolePermissionRepository.findAllByRoleNames(roles);

        if (!dbMappings.isEmpty()) {
            for (RolePermission mapping : dbMappings) {
                PermissionName permission = mapping.getPermission().getName();
                RoleName ownerRole = mapping.getRole().getName();
                if (isPermissionPermittedForApprovalState(ownerRole, permission, supplierApproved, deliveryPartnerApproved)) {
                    granted.add(permission);
                }
            }
            // Supplement any roles not yet populated in a fresh test DB
            for (RoleName role : roles) {
                boolean roleHasDbEntries = dbMappings.stream()
                        .anyMatch(rp -> rp.getRole().getName() == role);
                if (!roleHasDbEntries) {
                    applyDefaultRolePermissions(granted, role, supplierApproved, deliveryPartnerApproved);
                }
            }
            return granted;
        }

        for (RoleName role : roles) {
            applyDefaultRolePermissions(granted, role, supplierApproved, deliveryPartnerApproved);
        }
        return granted;
    }

    public List<PermissionName> toSortedList(Collection<PermissionName> permissions) {
        return permissions.stream()
                .distinct()
                .sorted(Comparator.comparing(Enum::name))
                .toList();
    }

    private void applyDefaultRolePermissions(
            EnumSet<PermissionName> target,
            RoleName role,
            boolean supplierApproved,
            boolean deliveryPartnerApproved
    ) {
        for (PermissionName permission : DEFAULT_ROLE_PERMISSIONS.getOrDefault(role, Set.of())) {
            if (isPermissionPermittedForApprovalState(role, permission, supplierApproved, deliveryPartnerApproved)) {
                target.add(permission);
            }
        }
    }

    private boolean isPermissionPermittedForApprovalState(
            RoleName role,
            PermissionName permission,
            boolean supplierApproved,
            boolean deliveryPartnerApproved
    ) {
        if (role == RoleName.SUPPLIER
                && (permission == PermissionName.MANAGE_OWN_PRODUCTS
                || permission == PermissionName.MANAGE_OWN_INVENTORY
                || permission == PermissionName.UPDATE_OWN_PRICES
                || permission == PermissionName.VIEW_OWN_INVENTORY_REPORTS
                || permission == PermissionName.VIEW_OWN_ORDERS
                || permission == PermissionName.MANAGE_OWN_SUPPLIER_ORDERS
                || permission == PermissionName.VIEW_SUPPLIER_LEDGER)
                && !supplierApproved) {
            return false;
        }
        if (role == RoleName.DELIVERY_PARTNER
                && (permission == PermissionName.MANAGE_ASSIGNED_DELIVERIES
                || permission == PermissionName.UPDATE_ASSIGNED_DELIVERY
                || permission == PermissionName.SUBMIT_DELIVERY_LOCATION
                || permission == PermissionName.VERIFY_DELIVERY_OTP
                || permission == PermissionName.RECORD_COD_COLLECTION)
                && !deliveryPartnerApproved) {
            return false;
        }
        return true;
    }

    private static Map<RoleName, Set<PermissionName>> buildDefaults() {
        Map<RoleName, Set<PermissionName>> map = new EnumMap<>(RoleName.class);
        map.put(RoleName.SUPER_ADMIN, EnumSet.of(
                PermissionName.MANAGE_ADMINS,
                PermissionName.MANAGE_USERS,
                PermissionName.MANAGE_PLATFORM_SETTINGS,
                PermissionName.VIEW_PLATFORM_REPORTS,
                PermissionName.APPROVE_SUPPLIERS,
                PermissionName.APPROVE_PRODUCTS,
                PermissionName.MANAGE_PRODUCTS,
                PermissionName.MANAGE_CATEGORIES,
                PermissionName.MANAGE_INVENTORY,
                PermissionName.UPDATE_PRICES,
                PermissionName.MANAGE_BULK_PRICING,
                PermissionName.RECORD_WASTAGE,
                PermissionName.VIEW_INVENTORY_REPORTS,
                PermissionName.MANAGE_ORDERS,
                PermissionName.MANAGE_DELIVERY_ZONES,
                PermissionName.VIEW_ORDER_REPORTS,
                PermissionName.VIEW_CATALOGUE,
                PermissionName.VIEW_PRODUCT_CATALOGUE,
                PermissionName.MANAGE_OWN_PROFILE,
                PermissionName.MANAGE_PURCHASES,
                PermissionName.APPROVE_PURCHASES,
                PermissionName.RECEIVE_GOODS,
                PermissionName.MANAGE_SUPPLIERS,
                PermissionName.VIEW_SUPPLIER_LEDGER,
                PermissionName.RECORD_SUPPLIER_PAYMENT,
                PermissionName.MANAGE_CUSTOMERS,
                PermissionName.MANAGE_QUOTATIONS,
                PermissionName.APPROVE_CUSTOMER_CREDIT,
                PermissionName.VIEW_CUSTOMER_LEDGER,
                PermissionName.RECORD_CUSTOMER_PAYMENT,
                PermissionName.MANAGE_EXPENSES,
                PermissionName.APPROVE_EXPENSES,
                PermissionName.MANAGE_WASTAGE,
                PermissionName.MANAGE_RETURNS,
                PermissionName.APPROVE_RETURNS,
                PermissionName.VIEW_FINANCIAL_REPORTS,
                PermissionName.EXPORT_BUSINESS_REPORTS,
                PermissionName.MANAGE_BUSINESS_SETTINGS,
                PermissionName.VIEW_PAYMENTS,
                PermissionName.RECONCILE_PAYMENTS,
                PermissionName.APPROVE_REFUNDS,
                PermissionName.PROCESS_REFUNDS,
                PermissionName.MANAGE_TAX_SETTINGS,
                PermissionName.MANAGE_INVOICES,
                PermissionName.ISSUE_CREDIT_NOTES,
                PermissionName.MANAGE_DELIVERY_PARTNERS,
                PermissionName.MANAGE_DELIVERY_SLOTS,
                PermissionName.ASSIGN_DELIVERIES,
                PermissionName.APPROVE_COD_SETTLEMENT,
                PermissionName.VIEW_DELIVERY_REPORTS,
                PermissionName.VIEW_BUSINESS_ANALYTICS,
                PermissionName.VIEW_SALES_ANALYTICS,
                PermissionName.VIEW_INVENTORY_ANALYTICS,
                PermissionName.VIEW_CUSTOMER_ANALYTICS,
                PermissionName.VIEW_SUPPLIER_ANALYTICS,
                PermissionName.VIEW_FINANCIAL_ANALYTICS,
                PermissionName.VIEW_PAYMENT_ANALYTICS,
                PermissionName.VIEW_DELIVERY_ANALYTICS,
                PermissionName.VIEW_FORECASTS,
                PermissionName.GENERATE_FORECASTS,
                PermissionName.APPROVE_REPLENISHMENT,
                PermissionName.MANAGE_SMART_ALERTS,
                PermissionName.USE_BUSINESS_ASSISTANT,
                PermissionName.GENERATE_REPORTS,
                PermissionName.EXPORT_FINANCIAL_REPORTS,
                PermissionName.MANAGE_REPORT_SCHEDULES,
                PermissionName.VIEW_ANALYTICS_JOBS,
                PermissionName.VIEW_KYC_DOCUMENTS,
                PermissionName.REVIEW_KYC_DOCUMENTS,
                PermissionName.APPROVE_KYC_DOCUMENTS,
                PermissionName.REJECT_KYC_DOCUMENTS,
                PermissionName.MANAGE_KYC_POLICIES,
                PermissionName.VIEW_KYC_AUDIT_LOGS
        ));
        map.put(RoleName.ADMIN, EnumSet.of(
                PermissionName.MANAGE_USERS,
                PermissionName.VIEW_PLATFORM_REPORTS,
                PermissionName.APPROVE_SUPPLIERS,
                PermissionName.APPROVE_PRODUCTS,
                PermissionName.MANAGE_PRODUCTS,
                PermissionName.MANAGE_CATEGORIES,
                PermissionName.MANAGE_INVENTORY,
                PermissionName.UPDATE_PRICES,
                PermissionName.MANAGE_BULK_PRICING,
                PermissionName.RECORD_WASTAGE,
                PermissionName.VIEW_INVENTORY_REPORTS,
                PermissionName.MANAGE_ORDERS,
                PermissionName.MANAGE_DELIVERY_ZONES,
                PermissionName.VIEW_ORDER_REPORTS,
                PermissionName.VIEW_CATALOGUE,
                PermissionName.VIEW_PRODUCT_CATALOGUE,
                PermissionName.MANAGE_OWN_PROFILE,
                PermissionName.MANAGE_PURCHASES,
                PermissionName.APPROVE_PURCHASES,
                PermissionName.RECEIVE_GOODS,
                PermissionName.MANAGE_SUPPLIERS,
                PermissionName.VIEW_SUPPLIER_LEDGER,
                PermissionName.RECORD_SUPPLIER_PAYMENT,
                PermissionName.MANAGE_CUSTOMERS,
                PermissionName.MANAGE_QUOTATIONS,
                PermissionName.APPROVE_CUSTOMER_CREDIT,
                PermissionName.VIEW_CUSTOMER_LEDGER,
                PermissionName.RECORD_CUSTOMER_PAYMENT,
                PermissionName.MANAGE_EXPENSES,
                PermissionName.APPROVE_EXPENSES,
                PermissionName.MANAGE_WASTAGE,
                PermissionName.MANAGE_RETURNS,
                PermissionName.APPROVE_RETURNS,
                PermissionName.VIEW_FINANCIAL_REPORTS,
                PermissionName.EXPORT_BUSINESS_REPORTS,
                PermissionName.VIEW_PAYMENTS,
                PermissionName.RECONCILE_PAYMENTS,
                PermissionName.APPROVE_REFUNDS,
                PermissionName.PROCESS_REFUNDS,
                PermissionName.MANAGE_INVOICES,
                PermissionName.ISSUE_CREDIT_NOTES,
                PermissionName.MANAGE_DELIVERY_PARTNERS,
                PermissionName.MANAGE_DELIVERY_SLOTS,
                PermissionName.ASSIGN_DELIVERIES,
                PermissionName.APPROVE_COD_SETTLEMENT,
                PermissionName.VIEW_DELIVERY_REPORTS,
                PermissionName.VIEW_BUSINESS_ANALYTICS,
                PermissionName.VIEW_SALES_ANALYTICS,
                PermissionName.VIEW_INVENTORY_ANALYTICS,
                PermissionName.VIEW_CUSTOMER_ANALYTICS,
                PermissionName.VIEW_SUPPLIER_ANALYTICS,
                PermissionName.VIEW_FINANCIAL_ANALYTICS,
                PermissionName.VIEW_PAYMENT_ANALYTICS,
                PermissionName.VIEW_DELIVERY_ANALYTICS,
                PermissionName.VIEW_FORECASTS,
                PermissionName.GENERATE_FORECASTS,
                PermissionName.APPROVE_REPLENISHMENT,
                PermissionName.MANAGE_SMART_ALERTS,
                PermissionName.USE_BUSINESS_ASSISTANT,
                PermissionName.GENERATE_REPORTS,
                PermissionName.VIEW_ANALYTICS_JOBS,
                PermissionName.VIEW_KYC_DOCUMENTS,
                PermissionName.REVIEW_KYC_DOCUMENTS,
                PermissionName.APPROVE_KYC_DOCUMENTS,
                PermissionName.REJECT_KYC_DOCUMENTS
        ));
        map.put(RoleName.CUSTOMER, EnumSet.of(
                PermissionName.VIEW_CATALOGUE,
                PermissionName.VIEW_PRODUCT_CATALOGUE,
                PermissionName.MANAGE_OWN_WISHLIST,
                PermissionName.MANAGE_OWN_CART,
                PermissionName.VIEW_OWN_ORDERS,
                PermissionName.PLACE_ORDERS,
                PermissionName.CANCEL_OWN_ORDERS,
                PermissionName.REQUEST_QUOTATION,
                PermissionName.VIEW_CUSTOMER_LEDGER,
                PermissionName.MANAGE_RETURNS,
                PermissionName.TRACK_OWN_ORDER,
                PermissionName.MANAGE_OWN_PROFILE,
                PermissionName.VIEW_OWN_ANALYTICS
        ));
        map.put(RoleName.SUPPLIER, EnumSet.of(
                PermissionName.MANAGE_OWN_PRODUCTS,
                PermissionName.MANAGE_OWN_INVENTORY,
                PermissionName.UPDATE_OWN_PRICES,
                PermissionName.VIEW_OWN_INVENTORY_REPORTS,
                PermissionName.VIEW_CATALOGUE,
                PermissionName.VIEW_PRODUCT_CATALOGUE,
                PermissionName.VIEW_OWN_ORDERS,
                PermissionName.MANAGE_OWN_SUPPLIER_ORDERS,
                PermissionName.VIEW_SUPPLIER_LEDGER,
                PermissionName.MANAGE_OWN_PROFILE,
                PermissionName.VIEW_OWN_ANALYTICS
        ));
        map.put(RoleName.DELIVERY_PARTNER, EnumSet.of(
                PermissionName.MANAGE_ASSIGNED_DELIVERIES,
                PermissionName.UPDATE_ASSIGNED_DELIVERY,
                PermissionName.SUBMIT_DELIVERY_LOCATION,
                PermissionName.VERIFY_DELIVERY_OTP,
                PermissionName.RECORD_COD_COLLECTION,
                PermissionName.VIEW_CATALOGUE,
                PermissionName.VIEW_PRODUCT_CATALOGUE,
                PermissionName.MANAGE_OWN_PROFILE,
                PermissionName.VIEW_OWN_KYC,
                PermissionName.MANAGE_OWN_KYC,
                PermissionName.VIEW_OWN_ANALYTICS
        ));
        return map;
    }
}
