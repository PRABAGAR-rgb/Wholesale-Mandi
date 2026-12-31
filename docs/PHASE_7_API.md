# Phase 7 REST API Reference (`/api/v1`)

| Domain | Method & Path | Authority / Role |
|---|---|---|
| Orders Ext | `GET /admin/orders` (advanced filters), `PATCH /admin/orders/{id}/metadata`, `POST /admin/orders/bulk-status` | `ADMIN` / `SUPER_ADMIN` (`PERM_MANAGE_ORDERS`) |
| Orders Export | `GET /admin/orders/export` | `PERM_MANAGE_ORDERS` & `PERM_EXPORT_BUSINESS_REPORTS` |
| Purchases | `POST\|GET /admin/purchases`, `GET\|PUT /admin/purchases/{id}`, `POST /admin/purchases/{id}/{submit\|approve\|send\|reject\|cancel}`, `GET /admin/purchases/reports` | `PERM_MANAGE_PURCHASES` / `PERM_APPROVE_PURCHASES` |
| Goods Receipts | `POST\|GET /admin/goods-receipts`, `GET /admin/goods-receipts/{id}` | `PERM_RECEIVE_GOODS` |
| CRM | `GET /admin/crm/customers`, `PATCH /admin/crm/customers/{id}/segment`, `GET /admin/crm/suppliers`, `PATCH /admin/crm/suppliers/{id}`, `GET /admin/crm/suppliers/{id}/performance` | `PERM_MANAGE_CUSTOMERS` / `PERM_MANAGE_SUPPLIERS` |
| Quotations (Customer) | `POST /quotations`, `GET /quotations/my`, `GET /quotations/{id}`, `POST /quotations/{id}/{accept\|reject\|request-revision\|convert-to-order}` | `CUSTOMER` (`PERM_REQUEST_QUOTATION`, `PERM_PLACE_ORDERS`) |
| Quotations (Admin) | `GET /admin/quotations`, `GET /admin/quotations/{id}`, `POST /admin/quotations/{id}/{respond\|revise\|reject}` | `PERM_MANAGE_QUOTATIONS` |
| Credit & Ledgers | `GET /admin/credit`, `PUT /admin/credit/customers/{customerId}`, `GET\|POST /admin/ledgers/customers/**`, `GET\|POST /admin/ledgers/suppliers/**` | `PERM_APPROVE_CUSTOMER_CREDIT`, `PERM_VIEW_*_LEDGER` |
| Payments & Aging | `POST\|GET /admin/payments`, `GET /admin/payments/{id}`, `POST /admin/payments/{id}/{confirm\|reverse}`, `GET /admin/payments/aging` | `PERM_RECORD_CUSTOMER_PAYMENT` / `PERM_RECORD_SUPPLIER_PAYMENT` |
| Expenses | `GET\|POST\|PUT /admin/expenses/categories/**`, `POST\|GET /admin/expenses`, `POST /admin/expenses/{id}/{submit\|approve\|reject\|reverse}` | `PERM_MANAGE_EXPENSES` / `PERM_APPROVE_EXPENSES` |
| Returns | `POST /returns`, `GET /returns/my`, `GET /returns/{id}`, `GET /admin/returns/customers`, `POST /admin/returns/customers/{id}/{approve\|reject\|inspect}`, `POST\|GET /admin/returns/purchases`, `POST /admin/returns/purchases/{id}/complete` | `CUSTOMER` (`PERM_MANAGE_RETURNS`) / `ADMIN` (`PERM_MANAGE_RETURNS`, `PERM_APPROVE_RETURNS`) |
| Wastage Approval | `POST /admin/inventory/wastage/{id}/{approve\|reject}` | `PERM_MANAGE_WASTAGE` |
| Customer Self Finance | `GET /customer/credit`, `GET /customer/ledger`, `GET /customer/payments` | `CUSTOMER` (`PERM_VIEW_CUSTOMER_LEDGER`) |
| Supplier Self ERP | `GET /supplier/purchase-orders`, `GET /supplier/goods-receipts`, `GET /supplier/ledger`, `GET /supplier/payments`, `GET /supplier/performance` | `SUPPLIER` (`PERM_MANAGE_OWN_SUPPLIER_ORDERS`, `PERM_VIEW_SUPPLIER_LEDGER`) |
| Dashboard & Settings | `GET /admin/business-dashboard`, `GET /admin/business-reports/{profit-loss\|profit-loss/export\|stock-valuation\|quotations}`, `GET /super-admin/erp-audit-logs`, `GET\|PUT /super-admin/business-settings` | `PERM_VIEW_FINANCIAL_REPORTS`, `SUPER_ADMIN` (`PERM_MANAGE_BUSINESS_SETTINGS`) |
