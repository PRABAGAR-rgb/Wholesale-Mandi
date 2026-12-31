# Business Dashboard, Reports & CSV Exports

- **Controllers**: `BusinessDashboardAndReportController`, `AdminOrderController`, `PurchaseController`, `BusinessPaymentController`.
- **Business Dashboard (`GET /api/v1/admin/business-dashboard`)**:
  - Evaluates date presets (`Today`, `Yesterday`, `Last 7 Days`, `Last 30 Days`, `This Month`, custom `fromDate`/`toDate`) normalized to configured business timezone (`Asia/Kolkata`).
  - Returns live server-computed metrics: `ordersCount`, `placedOrderValue`, `recognizedSales`, `purchasesTotal`, `collectedCustomerPayments`, `operatingExpenses`, `cogs`, `grossProfit`, `operatingProfit`, `outstandingCustomerCredit`, `outstandingSupplierPayables`, `availableInventoryValue`, `pendingPurchaseOrders`, `pendingQuotations`, `pendingReturnRequests`, `stockWastageValue`, `overduePaymentsAmount`, daily Recharts trend series, expense category breakdown, and top profitable vegetables.
- **Reports & Exports**:
  - Profit & Loss Statement: `GET /api/v1/admin/business-reports/profit-loss`
  - P&L CSV Export (formula-injection hardened via `CsvSanitizer`): `GET /api/v1/admin/business-reports/profit-loss/export`
  - Filtered Orders CSV Export: `GET /api/v1/admin/orders/export`
  - Inventory Stock Valuation: `GET /api/v1/admin/business-reports/stock-valuation`
  - Quotation Conversion Summary: `GET /api/v1/admin/business-reports/quotations`
  - Purchase Report: `GET /api/v1/admin/purchases/reports`
  - Payment Aging Report: `GET /api/v1/admin/payments/aging`
