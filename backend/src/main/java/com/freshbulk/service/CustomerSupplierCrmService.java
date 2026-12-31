package com.freshbulk.service;

import com.freshbulk.dto.common.PagedResponse;
import com.freshbulk.dto.erp.FinanceDtos;
import com.freshbulk.dto.erp.PurchaseDtos;
import com.freshbulk.dto.erp.ReturnAndOrderExtDtos;
import com.freshbulk.entity.CustomerProfile;
import com.freshbulk.entity.Order;
import com.freshbulk.entity.SupplierProfile;
import com.freshbulk.entity.User;
import com.freshbulk.enums.BusinessType;
import com.freshbulk.enums.CreditStatus;
import com.freshbulk.enums.CustomerSegment;
import com.freshbulk.enums.OrderStatus;
import com.freshbulk.enums.VerificationStatus;
import com.freshbulk.exception.ResourceNotFoundException;
import com.freshbulk.repository.CustomerCreditAccountRepository;
import com.freshbulk.repository.CustomerProfileRepository;
import com.freshbulk.repository.OrderRepository;
import com.freshbulk.repository.SupplierProfileRepository;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class CustomerSupplierCrmService {

    private final CustomerProfileRepository customerProfileRepository;
    private final SupplierProfileRepository supplierProfileRepository;
    private final CustomerCreditAccountRepository creditAccountRepository;
    private final OrderRepository orderRepository;
    private final CustomerLedgerService customerLedgerService;
    private final SupplierPerformanceService supplierPerformanceService;
    private final ErpAuditService erpAuditService;

    @Transactional(readOnly = true)
    public PagedResponse<ReturnAndOrderExtDtos.CustomerCrmSummaryDto> searchCustomers(
            BusinessType businessType,
            CustomerSegment segment,
            String search,
            int page,
            int size
    ) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 50));
        Page<CustomerProfile> p = customerProfileRepository.searchCustomers(
                businessType, segment, StringUtils.hasText(search) ? search.trim() : null, pageable);
        List<ReturnAndOrderExtDtos.CustomerCrmSummaryDto> dtos = p.getContent().stream()
                .map(this::toCustomerCrmDto)
                .toList();
        return PagedResponse.fromPage(new PageImpl<>(dtos, pageable, p.getTotalElements()));
    }

    @Transactional(readOnly = true)
    public ReturnAndOrderExtDtos.CustomerCrmSummaryDto getCustomerDetails(Long customerUserId) {
        CustomerProfile cp = customerProfileRepository.findByUserId(customerUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer profile not found for user: " + customerUserId));
        return toCustomerCrmDto(cp);
    }

    @Transactional
    public ReturnAndOrderExtDtos.CustomerCrmSummaryDto updateCustomerSegment(
            Long customerUserId,
            FinanceDtos.CustomerSegmentUpdateRequest req,
            Long actorUserId,
            HttpServletRequest httpRequest
    ) {
        CustomerProfile cp = customerProfileRepository.findByUserId(customerUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer profile not found for user: " + customerUserId));
        CustomerSegment prev = cp.getCustomerSegment();
        cp.setCustomerSegment(req.getCustomerSegment());
        cp = customerProfileRepository.save(cp);

        erpAuditService.record(
                actorUserId, "ADMIN", "CUSTOMER_SEGMENT_UPDATED", "CUSTOMER_PROFILE", cp.getId(),
                Map.of("segment", prev.name()), Map.of("segment", cp.getCustomerSegment().name()),
                "Customer segment updated by administrator", httpRequest
        );
        return toCustomerCrmDto(cp);
    }

    @Transactional(readOnly = true)
    public PagedResponse<ReturnAndOrderExtDtos.SupplierCrmSummaryDto> searchSuppliers(
            VerificationStatus status,
            String search,
            int page,
            int size
    ) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 50));
        Page<SupplierProfile> p = supplierProfileRepository.searchSuppliers(
                status, StringUtils.hasText(search) ? search.trim() : null, pageable);
        List<ReturnAndOrderExtDtos.SupplierCrmSummaryDto> dtos = p.getContent().stream()
                .map(this::toSupplierCrmDto)
                .toList();
        return PagedResponse.fromPage(new PageImpl<>(dtos, pageable, p.getTotalElements()));
    }

    @Transactional(readOnly = true)
    public ReturnAndOrderExtDtos.SupplierCrmSummaryDto getSupplierDetails(Long supplierId) {
        SupplierProfile sp = supplierProfileRepository.findById(supplierId)
                .orElseThrow(() -> new ResourceNotFoundException("Supplier not found: " + supplierId));
        return toSupplierCrmDto(sp);
    }

    @Transactional
    public ReturnAndOrderExtDtos.SupplierCrmSummaryDto updateSupplierCrmNotes(
            Long supplierId,
            ReturnAndOrderExtDtos.UpdateSupplierCrmRequest req,
            Long actorUserId,
            HttpServletRequest httpRequest
    ) {
        SupplierProfile sp = supplierProfileRepository.findById(supplierId)
                .orElseThrow(() -> new ResourceNotFoundException("Supplier not found: " + supplierId));
        if (req.getSupplierCategory() != null) {
            sp.setSupplierCategory(StringUtils.hasText(req.getSupplierCategory()) ? req.getSupplierCategory().trim() : null);
        }
        if (req.getInternalNotes() != null) {
            sp.setInternalNotes(StringUtils.hasText(req.getInternalNotes()) ? req.getInternalNotes().trim() : null);
        }
        sp = supplierProfileRepository.save(sp);
        erpAuditService.record(
                actorUserId, "ADMIN", "SUPPLIER_CRM_UPDATED", "SUPPLIER_PROFILE", sp.getId(),
                null, Map.of("supplierCategory", String.valueOf(sp.getSupplierCategory())),
                "Supplier CRM profile updated", httpRequest
        );
        return toSupplierCrmDto(sp);
    }

    private ReturnAndOrderExtDtos.CustomerCrmSummaryDto toCustomerCrmDto(CustomerProfile cp) {
        User u = cp.getUser();
        List<Order> orders = orderRepository.findByCustomerId(u.getId());
        long completed = orders.stream().filter(o -> o.getOrderStatus() == OrderStatus.DELIVERED).count();
        long cancelled = orders.stream().filter(o -> o.getOrderStatus() == OrderStatus.CANCELLED || o.getOrderStatus() == OrderStatus.REJECTED).count();
        BigDecimal recognized = orders.stream()
                .filter(o -> o.getOrderStatus() == OrderStatus.DELIVERED)
                .map(Order::getTotalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2, RoundingMode.HALF_UP);
        Instant lastOrder = orders.stream().map(Order::getPlacedAt).max(Comparator.naturalOrder()).orElse(null);
        BigDecimal outstanding = customerLedgerService.getOutstandingBalance(u.getId());
        var creditAcc = creditAccountRepository.findByCustomerId(u.getId()).orElse(null);

        return ReturnAndOrderExtDtos.CustomerCrmSummaryDto.builder()
                .customerId(u.getId())
                .profileId(cp.getId())
                .fullName(u.getFullName())
                .profileImageUrl(u.getProfileImageUrl())
                .businessName(cp.getBusinessName())
                .businessType(cp.getBusinessType())
                .customerSegment(cp.getCustomerSegment())
                .email(u.getEmail())
                .phoneNumber(u.getPhoneNumber())
                .emailVerified(u.isEmailVerified())
                .accountStatus(u.getAccountStatus().name())
                .totalOrders(orders.size())
                .completedOrders(completed)
                .cancelledOrders(cancelled)
                .totalRecognizedPurchases(recognized)
                .outstandingBalance(outstanding)
                .creditStatus(creditAcc != null ? creditAcc.getCreditStatus() : CreditStatus.NOT_APPROVED)
                .creditLimit(creditAcc != null ? creditAcc.getCreditLimit() : BigDecimal.ZERO.setScale(2))
                .lastOrderAt(lastOrder)
                .build();
    }

    private ReturnAndOrderExtDtos.SupplierCrmSummaryDto toSupplierCrmDto(SupplierProfile sp) {
        PurchaseDtos.SupplierPerformanceDto perf = supplierPerformanceService.calculateSupplierPerformance(sp.getId());
        return ReturnAndOrderExtDtos.SupplierCrmSummaryDto.builder()
                .supplierId(sp.getId())
                .userId(sp.getUser().getId())
                .supplierName(sp.getSupplierName())
                .farmName(sp.getFarmName())
                .email(sp.getUser().getEmail())
                .phoneNumber(sp.getUser().getPhoneNumber())
                .supplierCategory(sp.getSupplierCategory())
                .internalNotes(sp.getInternalNotes())
                .verificationStatus(sp.getVerificationStatus())
                .totalPurchaseOrders(perf.getTotalPurchaseOrders())
                .totalAcceptedPurchaseValue(perf.getTotalAcceptedPurchaseValue())
                .totalPaid(perf.getTotalPaidAmount())
                .outstandingPayable(perf.getOutstandingPayable())
                .onTimeDeliveryPercentage(perf.getOnTimeDeliveryPercentage())
                .rejectionPercentage(perf.getRejectionPercentage())
                .build();
    }
}
