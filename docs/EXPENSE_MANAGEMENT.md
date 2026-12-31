# Business Operating Expense Management (`AWM-EXP-YYYYMMDD-000001`)

- **Entities**: `ExpenseCategory` (13 seeded operational categories including Mandi Stall Rent, Cold Storage Electricity, Diesel & Transport, Loading/Unloading Labor, Packaging Crates, Spoilage & Dumping) and `BusinessExpense`.
- **Controller & Service**: `ExpenseController` + `ExpenseService`.
- **Separation of Duties**:
  - When `business_settings.separateExpenseApprover = true`, the creator of a `PENDING_APPROVAL` expense cannot approve their own expense (`403 Forbidden`), requiring an independent approver (`SUPER_ADMIN` or another authorized `ADMIN`).
  - Reversing an `APPROVED` expense marks it `REVERSED` with an audit trail (`ErpAuditLog`).
- **P&L Scope**: Only `APPROVED` operating expenses enter `Operating Profit`; `REJECTED`, `DRAFT`, `PENDING_APPROVAL`, and `REVERSED` expenses are excluded.
