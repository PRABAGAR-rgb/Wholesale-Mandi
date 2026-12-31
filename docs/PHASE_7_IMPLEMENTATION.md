# Phase 7 Implementation Architecture — Arun Wholesale Mandi (FreshBulk)

Phase 7 extends the Phase 1–6 wholesale vegetable marketplace into an integrated ERP business management platform while preserving all authentication, multi-tab session isolation, centralized Gmail SMTP outbox, FEFO batch inventory, and Cash-on-Delivery checkout workflows.

## Key Modules Implemented
1. **Flyway Migration (`V19__phase7_erp_business_management.sql`)**:
   - Extends `orders`, `payments`, `customer_profiles`, `supplier_profiles`, `inventory_batches`, `wastage_records`, and `notifications`.
   - Adds 25 ERP tables including `erp_number_sequences`, `business_settings`, `purchase_orders`, `purchase_order_items`, `purchase_order_history`, `goods_receipts`, `goods_receipt_items`, `quotation_requests`, `quotation_items`, `quotation_versions`, `customer_credit_accounts`, `customer_credit_commitments`, `business_payments`, `payment_allocations`, `customer_ledger_entries`, `supplier_ledger_entries`, `expense_categories`, `business_expenses`, `inventory_cost_records`, `customer_returns`, `customer_return_items`, `purchase_returns`, `purchase_return_items`, `erp_audit_logs`, and `payment_due_reminders`.
   - Seeds 13 `expense_categories`, default `business_settings` (`Asia/Kolkata`, `INR`), and 20 Phase 7 RBAC permissions (`PERM_MANAGE_PURCHASES` through `PERM_MANAGE_BUSINESS_SETTINGS`).
2. **Backend Services (`com.freshbulk.service`)**:
   - `ErpNumberService`, `ErpAuditService`, `BusinessSettingsService`
   - `PurchaseService`, `GoodsReceiptService`, `SupplierPerformanceService`
   - `QuotationService`, `CustomerSupplierCrmService`
   - `CreditManagementService`, `CustomerLedgerService`, `SupplierLedgerService`
   - `BusinessPaymentService`, `PaymentDueReminderScheduler`, `ExpenseService`
   - `InventoryCostService`, `ProfitCalculationService`, `BusinessReportService`, `ReturnService`, `WastageService`
3. **Frontend ERP Workspace (`frontend/src/pages/`)**:
   - Admin & Super Admin collapsible sidebar modules across `Dashboard`, `Sales`, `Purchases`, `Inventory`, `Customers`, `Suppliers`, `Finance`, `Reports`, and `Settings`.
   - Customer self-service pages: `RequestQuotation`, `MyQuotations`, `MyCreditAccount`, `MyPaymentHistory`, `MyReturns`, plus `CREDIT` toggle on `CheckoutPage` when approved.
   - Supplier scoped pages: `SupplierPurchaseOrders`, `SupplierGoodsReceipts`, `SupplierPayments`, `SupplierLedger`, `SupplierPerformance`.
