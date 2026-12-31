# Phase 7 Security & Governance Controls

- **RBAC Permissions (`V19` + `PermissionService`)**:
  - Added 20 granular ERP permissions (`MANAGE_PURCHASES`, `APPROVE_PURCHASES`, `RECEIVE_GOODS`, `MANAGE_SUPPLIERS`, `VIEW_SUPPLIER_LEDGER`, `RECORD_SUPPLIER_PAYMENT`, `MANAGE_CUSTOMERS`, `MANAGE_QUOTATIONS`, `REQUEST_QUOTATION`, `APPROVE_CUSTOMER_CREDIT`, `VIEW_CUSTOMER_LEDGER`, `RECORD_CUSTOMER_PAYMENT`, `MANAGE_EXPENSES`, `APPROVE_EXPENSES`, `MANAGE_WASTAGE`, `MANAGE_RETURNS`, `APPROVE_RETURNS`, `VIEW_FINANCIAL_REPORTS`, `EXPORT_BUSINESS_REPORTS`, `MANAGE_BUSINESS_SETTINGS`).
  - `SUPER_ADMIN` retains all permissions including `MANAGE_BUSINESS_SETTINGS` and `GET /api/v1/super-admin/erp-audit-logs`.
- **Resource & Ownership Isolation**:
  - Customers can access only their own quotations, credit account, ledger entries, payment history, and return claims (`QuotationService`, `CustomerErpFinanceController`, `ReturnService`).
  - Customers cannot self-approve credit limits (`403 Forbidden`).
  - Suppliers can access only their own POs, GRNs, supplier ledger, settlements, and performance scorecards (`SupplierErpController` resolves authenticated supplier profile ID).
- **Separation of Duties & Immutability**:
  - `ExpenseService` prevents creator self-approval when `separateExpenseApprover = true` (`403 Forbidden`).
  - Customer and supplier ledgers are append-only; reversals post compensating `REVERSAL` rows linked to `reversedEntryId`.
  - Formula injection protection applied via `CsvSanitizer` on CSV exports (`=`, `+`, `-`, `@`, `\t`, `\r` prefix sanitization).
  - Independent browser-tab sessions, JWT validation, CSRF rules, and one-time email verification remain intact.
