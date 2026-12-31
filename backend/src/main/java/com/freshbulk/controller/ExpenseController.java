package com.freshbulk.controller;

import com.freshbulk.dto.ApiResponse;
import com.freshbulk.dto.common.PagedResponse;
import com.freshbulk.dto.erp.FinanceDtos;
import com.freshbulk.enums.ExpenseApprovalStatus;
import com.freshbulk.security.SecurityUtils;
import com.freshbulk.service.ExpenseService;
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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/expenses")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
@Tag(name = "Expense Management", description = "Operating expense categories, expense submission, approval, and reversal")
public class ExpenseController {

    private final ExpenseService expenseService;

    @GetMapping("/categories")
    @PreAuthorize("hasAuthority('PERM_MANAGE_EXPENSES')")
    public ResponseEntity<ApiResponse<List<FinanceDtos.ExpenseCategoryDto>>> listCategories(
            @RequestParam(defaultValue = "false") boolean activeOnly
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Expense categories retrieved", expenseService.listCategories(activeOnly)));
    }

    @PostMapping("/categories")
    @PreAuthorize("hasAuthority('PERM_MANAGE_EXPENSES')")
    public ResponseEntity<ApiResponse<FinanceDtos.ExpenseCategoryDto>> createCategory(
            @Valid @RequestBody FinanceDtos.ExpenseCategoryRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Expense category created", expenseService.upsertCategory(null, request)));
    }

    @PutMapping("/categories/{id}")
    @PreAuthorize("hasAuthority('PERM_MANAGE_EXPENSES')")
    public ResponseEntity<ApiResponse<FinanceDtos.ExpenseCategoryDto>> updateCategory(
            @PathVariable Long id,
            @Valid @RequestBody FinanceDtos.ExpenseCategoryRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Expense category updated", expenseService.upsertCategory(id, request)));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('PERM_MANAGE_EXPENSES')")
    public ResponseEntity<ApiResponse<FinanceDtos.BusinessExpenseDto>> createExpense(
            @Valid @RequestBody FinanceDtos.CreateExpenseRequest request,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Expense recorded", expenseService.createExpense(request, SecurityUtils.getCurrentUserId(), httpRequest)));
    }

    @GetMapping
    @PreAuthorize("hasAnyAuthority('PERM_MANAGE_EXPENSES', 'PERM_APPROVE_EXPENSES', 'PERM_VIEW_FINANCIAL_REPORTS')")
    public ResponseEntity<ApiResponse<PagedResponse<FinanceDtos.BusinessExpenseDto>>> listExpenses(
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) ExpenseApprovalStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Expenses retrieved",
                expenseService.searchExpenses(categoryId, status, fromDate, toDate, search, page, size)
        ));
    }

    @PostMapping("/{id}/submit")
    @PreAuthorize("hasAuthority('PERM_MANAGE_EXPENSES')")
    public ResponseEntity<ApiResponse<FinanceDtos.BusinessExpenseDto>> submitExpense(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok("Expense submitted for approval", expenseService.submitExpense(id, SecurityUtils.getCurrentUserId())));
    }

    @PostMapping("/{id}/approve")
    @PreAuthorize("hasAuthority('PERM_APPROVE_EXPENSES')")
    public ResponseEntity<ApiResponse<FinanceDtos.BusinessExpenseDto>> approveExpense(
            @PathVariable Long id,
            HttpServletRequest httpRequest
    ) {
        boolean isSuperAdmin = SecurityUtils.hasRole("SUPER_ADMIN");
        return ResponseEntity.ok(ApiResponse.ok(
                "Expense approved",
                expenseService.approveExpense(id, SecurityUtils.getCurrentUserId(), isSuperAdmin, httpRequest)
        ));
    }

    @PostMapping("/{id}/reject")
    @PreAuthorize("hasAuthority('PERM_APPROVE_EXPENSES')")
    public ResponseEntity<ApiResponse<FinanceDtos.BusinessExpenseDto>> rejectExpense(
            @PathVariable Long id,
            @Valid @RequestBody FinanceDtos.ReverseReasonRequest request,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Expense rejected",
                expenseService.rejectExpense(id, request.getReason(), SecurityUtils.getCurrentUserId(), httpRequest)
        ));
    }

    @PostMapping("/{id}/reverse")
    @PreAuthorize("hasAuthority('PERM_APPROVE_EXPENSES')")
    public ResponseEntity<ApiResponse<FinanceDtos.BusinessExpenseDto>> reverseExpense(
            @PathVariable Long id,
            @Valid @RequestBody FinanceDtos.ReverseReasonRequest request,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Expense reversed",
                expenseService.reverseExpense(id, request.getReason(), SecurityUtils.getCurrentUserId(), httpRequest)
        ));
    }
}
