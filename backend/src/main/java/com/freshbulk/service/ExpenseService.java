package com.freshbulk.service;

import com.freshbulk.dto.common.PagedResponse;
import com.freshbulk.dto.erp.FinanceDtos;
import com.freshbulk.entity.BusinessExpense;
import com.freshbulk.entity.ExpenseCategory;
import com.freshbulk.entity.Order;
import com.freshbulk.entity.PurchaseOrder;
import com.freshbulk.entity.User;
import com.freshbulk.enums.ExpenseApprovalStatus;
import com.freshbulk.enums.NotificationType;
import com.freshbulk.exception.BadRequestException;
import com.freshbulk.exception.DuplicateResourceException;
import com.freshbulk.exception.ForbiddenActionException;
import com.freshbulk.exception.ResourceNotFoundException;
import com.freshbulk.repository.BusinessExpenseRepository;
import com.freshbulk.repository.ExpenseCategoryRepository;
import com.freshbulk.repository.OrderRepository;
import com.freshbulk.repository.PurchaseOrderRepository;
import com.freshbulk.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Business operating expense recording, configurable separation-of-duties approval workflow,
 * and receipt validation.
 */
@Service
@RequiredArgsConstructor
public class ExpenseService {

    private final BusinessExpenseRepository expenseRepository;
    private final ExpenseCategoryRepository categoryRepository;
    private final OrderRepository orderRepository;
    private final PurchaseOrderRepository purchaseOrderRepository;
    private final UserRepository userRepository;
    private final ErpNumberService numberService;
    private final BusinessSettingsService settingsService;
    private final ErpAuditService erpAuditService;
    private final NotificationService notificationService;

    @Transactional(readOnly = true)
    public List<FinanceDtos.ExpenseCategoryDto> listCategories(boolean activeOnly) {
        List<ExpenseCategory> cats = activeOnly
                ? categoryRepository.findByActiveTrueOrderByNameAsc()
                : categoryRepository.findAll();
        return cats.stream().map(c -> FinanceDtos.ExpenseCategoryDto.builder()
                .id(c.getId())
                .name(c.getName())
                .code(c.getCode())
                .description(c.getDescription())
                .active(c.isActive())
                .build()).toList();
    }

    @Transactional
    public FinanceDtos.ExpenseCategoryDto upsertCategory(Long id, FinanceDtos.ExpenseCategoryRequest req) {
        String code = req.getCode().trim().toUpperCase();
        ExpenseCategory cat = id != null
                ? categoryRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Expense category not found: " + id))
                : new ExpenseCategory();
        if (id == null && categoryRepository.findByCodeIgnoreCase(code).isPresent()) {
            throw new DuplicateResourceException("Expense category code already exists: " + code);
        }
        cat.setName(req.getName().trim());
        cat.setCode(code);
        cat.setDescription(StringUtils.hasText(req.getDescription()) ? req.getDescription().trim() : null);
        if (req.getActive() != null) cat.setActive(req.getActive());
        cat = categoryRepository.save(cat);
        return FinanceDtos.ExpenseCategoryDto.builder()
                .id(cat.getId())
                .name(cat.getName())
                .code(cat.getCode())
                .description(cat.getDescription())
                .active(cat.isActive())
                .build();
    }

    @Transactional
    public FinanceDtos.BusinessExpenseDto createExpense(
            FinanceDtos.CreateExpenseRequest req,
            Long actorUserId,
            HttpServletRequest httpRequest
    ) {
        ExpenseCategory category = categoryRepository.findById(req.getCategoryId())
                .orElseThrow(() -> new ResourceNotFoundException("Expense category not found: " + req.getCategoryId()));
        User creator = userRepository.findById(actorUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Creator not found"));

        if (StringUtils.hasText(req.getReceiptUrl()) && !isSafeReceiptUrl(req.getReceiptUrl())) {
            throw new BadRequestException("Invalid receipt attachment path or URL");
        }

        Order relatedOrder = req.getRelatedOrderId() != null
                ? orderRepository.findById(req.getRelatedOrderId())
                .orElseThrow(() -> new ResourceNotFoundException("Order not found: " + req.getRelatedOrderId()))
                : null;
        PurchaseOrder relatedPo = req.getRelatedPurchaseOrderId() != null
                ? purchaseOrderRepository.findById(req.getRelatedPurchaseOrderId())
                .orElseThrow(() -> new ResourceNotFoundException("Purchase order not found: " + req.getRelatedPurchaseOrderId()))
                : null;

        var settings = settingsService.getOrInitializeSettings();
        BusinessExpense exp = new BusinessExpense();
        exp.setExpenseReference(numberService.nextNumber("EXP"));
        exp.setCategory(category);
        exp.setAmount(req.getAmount().setScale(2, RoundingMode.HALF_UP));
        exp.setExpenseDate(req.getExpenseDate() != null ? req.getExpenseDate() : LocalDate.now(settingsService.getConfiguredZone()));
        exp.setPaymentMethod(req.getPaymentMethod().trim().toUpperCase());
        exp.setDescription(req.getDescription().trim());
        exp.setRelatedOrder(relatedOrder);
        exp.setRelatedPurchaseOrder(relatedPo);
        exp.setReceiptUrl(StringUtils.hasText(req.getReceiptUrl()) ? req.getReceiptUrl().trim() : null);
        exp.setCreatedBy(creator);

        if (req.isSubmitForApproval()) {
            exp.setApprovalStatus(settings.isExpenseApprovalRequired()
                    ? ExpenseApprovalStatus.PENDING_APPROVAL
                    : ExpenseApprovalStatus.RECORDED);
            if (!settings.isExpenseApprovalRequired()) {
                exp.setApprovedBy(creator);
                exp.setApprovedAt(Instant.now());
            }
        } else {
            exp.setApprovalStatus(ExpenseApprovalStatus.DRAFT);
        }

        exp = expenseRepository.save(exp);

        erpAuditService.record(
                actorUserId,
                "ADMIN",
                "EXPENSE_CREATED",
                "BUSINESS_EXPENSE",
                exp.getId(),
                null,
                Map.of("ref", exp.getExpenseReference(), "amount", exp.getAmount(), "status", exp.getApprovalStatus().name()),
                exp.getDescription(),
                httpRequest
        );
        return getExpense(exp.getId());
    }

    @Transactional
    public FinanceDtos.BusinessExpenseDto submitExpense(Long id, Long actorUserId) {
        BusinessExpense exp = expenseRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Expense not found: " + id));
        if (exp.getApprovalStatus() != ExpenseApprovalStatus.DRAFT && exp.getApprovalStatus() != ExpenseApprovalStatus.REJECTED) {
            throw new BadRequestException("Only DRAFT or REJECTED expenses can be submitted");
        }
        exp.setApprovalStatus(ExpenseApprovalStatus.PENDING_APPROVAL);
        exp.setRejectionReason(null);
        expenseRepository.save(exp);
        return getExpense(exp.getId());
    }

    @Transactional
    public FinanceDtos.BusinessExpenseDto approveExpense(Long id, Long approverUserId, boolean isSuperAdmin, HttpServletRequest httpRequest) {
        BusinessExpense exp = expenseRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Expense not found: " + id));
        if (exp.getApprovalStatus() != ExpenseApprovalStatus.PENDING_APPROVAL && exp.getApprovalStatus() != ExpenseApprovalStatus.DRAFT) {
            throw new BadRequestException("Expense in status " + exp.getApprovalStatus() + " cannot be approved");
        }
        boolean separateApprover = settingsService.getOrInitializeSettings().isSeparateExpenseApprover();
        if (separateApprover && !isSuperAdmin && exp.getCreatedBy().getId().equals(approverUserId)) {
            throw new ForbiddenActionException("Separation of duties prevents approving your own expense entry");
        }
        User approver = userRepository.findById(approverUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Approver not found"));

        ExpenseApprovalStatus prev = exp.getApprovalStatus();
        exp.setApprovalStatus(ExpenseApprovalStatus.APPROVED);
        exp.setApprovedBy(approver);
        exp.setApprovedAt(Instant.now());
        expenseRepository.save(exp);

        erpAuditService.record(
                approverUserId,
                isSuperAdmin ? "SUPER_ADMIN" : "ADMIN",
                "EXPENSE_APPROVED",
                "BUSINESS_EXPENSE",
                exp.getId(),
                Map.of("status", prev.name()),
                Map.of("status", ExpenseApprovalStatus.APPROVED.name(), "amount", exp.getAmount()),
                "Expense approved and posted",
                httpRequest
        );
        notificationService.notifyUser(
                exp.getCreatedBy(),
                "Expense Approved: " + exp.getExpenseReference(),
                "Expense " + exp.getExpenseReference() + " (INR " + exp.getAmount() + ") was approved.",
                NotificationType.EXPENSE_UPDATE,
                "BUSINESS_EXPENSE",
                exp.getId()
        );
        return getExpense(exp.getId());
    }

    @Transactional
    public FinanceDtos.BusinessExpenseDto rejectExpense(Long id, String reason, Long actorUserId, HttpServletRequest httpRequest) {
        BusinessExpense exp = expenseRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Expense not found: " + id));
        if (exp.getApprovalStatus() != ExpenseApprovalStatus.PENDING_APPROVAL) {
            throw new BadRequestException("Only PENDING_APPROVAL expenses can be rejected");
        }
        exp.setApprovalStatus(ExpenseApprovalStatus.REJECTED);
        exp.setRejectionReason(reason.trim());
        expenseRepository.save(exp);

        erpAuditService.record(
                actorUserId,
                "ADMIN",
                "EXPENSE_REJECTED",
                "BUSINESS_EXPENSE",
                exp.getId(),
                Map.of("status", ExpenseApprovalStatus.PENDING_APPROVAL.name()),
                Map.of("status", ExpenseApprovalStatus.REJECTED.name()),
                reason,
                httpRequest
        );
        return getExpense(exp.getId());
    }

    @Transactional
    public FinanceDtos.BusinessExpenseDto reverseExpense(Long id, String reason, Long actorUserId, HttpServletRequest httpRequest) {
        BusinessExpense exp = expenseRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Expense not found: " + id));
        if (exp.getApprovalStatus() != ExpenseApprovalStatus.APPROVED && exp.getApprovalStatus() != ExpenseApprovalStatus.RECORDED) {
            throw new BadRequestException("Only posted APPROVED or RECORDED expenses can be reversed");
        }
        ExpenseApprovalStatus prev = exp.getApprovalStatus();
        exp.setApprovalStatus(ExpenseApprovalStatus.REVERSED);
        exp.setReversalReason(reason.trim());
        expenseRepository.save(exp);

        erpAuditService.record(
                actorUserId,
                "ADMIN",
                "EXPENSE_REVERSED",
                "BUSINESS_EXPENSE",
                exp.getId(),
                Map.of("status", prev.name()),
                Map.of("status", ExpenseApprovalStatus.REVERSED.name()),
                reason,
                httpRequest
        );
        return getExpense(exp.getId());
    }

    @Transactional(readOnly = true)
    public FinanceDtos.BusinessExpenseDto getExpense(Long id) {
        BusinessExpense e = expenseRepository.findByIdWithDetails(id)
                .orElseThrow(() -> new ResourceNotFoundException("Expense not found: " + id));
        return toDto(e);
    }

    @Transactional(readOnly = true)
    public PagedResponse<FinanceDtos.BusinessExpenseDto> searchExpenses(
            Long categoryId,
            ExpenseApprovalStatus status,
            LocalDate fromDate,
            LocalDate toDate,
            String search,
            int page,
            int size
    ) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 50));
        Page<BusinessExpense> ePage = expenseRepository.searchExpenses(
                categoryId, status, fromDate, toDate, StringUtils.hasText(search) ? search.trim() : null, pageable);
        List<FinanceDtos.BusinessExpenseDto> dtos = ePage.getContent().stream().map(this::toDto).toList();
        return PagedResponse.fromPage(new PageImpl<>(dtos, pageable, ePage.getTotalElements()));
    }

    private boolean isSafeReceiptUrl(String url) {
        String clean = url.trim().toLowerCase();
        return clean.startsWith("/uploads/") || clean.startsWith("http://") || clean.startsWith("https://");
    }

    private FinanceDtos.BusinessExpenseDto toDto(BusinessExpense e) {
        return FinanceDtos.BusinessExpenseDto.builder()
                .id(e.getId())
                .expenseReference(e.getExpenseReference())
                .categoryId(e.getCategory().getId())
                .categoryName(e.getCategory().getName())
                .amount(e.getAmount())
                .expenseDate(e.getExpenseDate())
                .paymentMethod(e.getPaymentMethod())
                .description(e.getDescription())
                .relatedOrderId(e.getRelatedOrder() != null ? e.getRelatedOrder().getId() : null)
                .relatedPurchaseOrderId(e.getRelatedPurchaseOrder() != null ? e.getRelatedPurchaseOrder().getId() : null)
                .receiptUrl(e.getReceiptUrl())
                .approvalStatus(e.getApprovalStatus())
                .rejectionReason(e.getRejectionReason())
                .reversalReason(e.getReversalReason())
                .createdByName(e.getCreatedBy() != null ? e.getCreatedBy().getFullName() : null)
                .approvedByName(e.getApprovedBy() != null ? e.getApprovedBy().getFullName() : null)
                .approvedAt(e.getApprovedAt())
                .createdAt(e.getCreatedAt())
                .build();
    }
}
