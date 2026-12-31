import api from './api';

const cleanParams = (params = {}) =>
  Object.fromEntries(
    Object.entries(params).filter(([, v]) => v !== '' && v !== null && v !== undefined)
  );

export const erpService = {
  // Business Dashboard & Reports
  getBusinessDashboard: async (params = {}) => {
    const res = await api.get('/admin/business-dashboard', { params: cleanParams(params) });
    return res.data?.data;
  },
  getProfitLossReport: async (params = {}) => {
    const res = await api.get('/admin/business-reports/profit-loss', { params: cleanParams(params) });
    return res.data?.data;
  },
  exportProfitLossCsv: async (params = {}) => {
    const res = await api.get('/admin/business-reports/profit-loss/export', {
      params: cleanParams(params),
      responseType: 'blob',
    });
    return res.data;
  },
  getStockValuation: async () => {
    const res = await api.get('/admin/business-reports/stock-valuation');
    return res.data?.data || [];
  },
  getQuotationConversionReport: async () => {
    const res = await api.get('/admin/business-reports/quotations');
    return res.data?.data;
  },
  getErpAuditLogs: async (params = {}) => {
    const res = await api.get('/super-admin/erp-audit-logs', { params: cleanParams(params) });
    return res.data?.data;
  },
  getBusinessSettings: async () => {
    const res = await api.get('/super-admin/business-settings');
    return res.data?.data;
  },
  updateBusinessSettings: async (payload) => {
    const res = await api.put('/super-admin/business-settings', payload);
    return res.data?.data;
  },

  // Purchase Management
  listPurchases: async (params = {}) => {
    const res = await api.get('/admin/purchases', { params: cleanParams(params) });
    return res.data?.data;
  },
  getPurchase: async (id) => {
    const res = await api.get(`/admin/purchases/${id}`);
    return res.data?.data;
  },
  createPurchase: async (payload) => {
    const res = await api.post('/admin/purchases', payload);
    return res.data?.data;
  },
  submitPurchase: async (id) => {
    const res = await api.post(`/admin/purchases/${id}/submit`);
    return res.data?.data;
  },
  approvePurchase: async (id, payload = {}) => {
    const res = await api.post(`/admin/purchases/${id}/approve`, payload);
    return res.data?.data;
  },
  sendPurchaseToSupplier: async (id) => {
    const res = await api.post(`/admin/purchases/${id}/send`);
    return res.data?.data;
  },
  rejectPurchase: async (id, reason) => {
    const res = await api.post(`/admin/purchases/${id}/reject`, { reason });
    return res.data?.data;
  },
  cancelPurchase: async (id, reason) => {
    const res = await api.post(`/admin/purchases/${id}/cancel`, { reason });
    return res.data?.data;
  },
  getPurchaseReport: async (params = {}) => {
    const res = await api.get('/admin/purchases/reports', { params: cleanParams(params) });
    return res.data?.data;
  },

  // Goods Receipts (GRN)
  listGoodsReceipts: async (params = {}) => {
    const res = await api.get('/admin/goods-receipts', { params: cleanParams(params) });
    return res.data?.data;
  },
  createGoodsReceipt: async (payload) => {
    const res = await api.post('/admin/goods-receipts', payload);
    return res.data?.data;
  },

  // CRM (Customers & Suppliers)
  listCrmCustomers: async (params = {}) => {
    const res = await api.get('/admin/crm/customers', { params: cleanParams(params) });
    return res.data?.data;
  },
  updateCustomerSegment: async (customerId, customerSegment) => {
    const res = await api.patch(`/admin/crm/customers/${customerId}/segment`, { customerSegment });
    return res.data?.data;
  },
  listCrmSuppliers: async (params = {}) => {
    const res = await api.get('/admin/crm/suppliers', { params: cleanParams(params) });
    return res.data?.data;
  },
  updateSupplierNotes: async (supplierId, payload) => {
    const res = await api.patch(`/admin/crm/suppliers/${supplierId}`, payload);
    return res.data?.data;
  },
  getSupplierPerformance: async (supplierId) => {
    const res = await api.get(`/admin/crm/suppliers/${supplierId}/performance`);
    return res.data?.data;
  },

  // Quotations (Customer & Admin)
  createQuotation: async (payload) => {
    const res = await api.post('/quotations', payload);
    return res.data?.data;
  },
  listMyQuotations: async (params = {}) => {
    const res = await api.get('/quotations/my', { params: cleanParams(params) });
    return res.data?.data;
  },
  acceptQuotation: async (id) => {
    const res = await api.post(`/quotations/${id}/accept`);
    return res.data?.data;
  },
  rejectCustomerQuotation: async (id, reason) => {
    const res = await api.post(`/quotations/${id}/reject`, { reason });
    return res.data?.data;
  },
  requestQuotationRevision: async (id, notes) => {
    const res = await api.post(`/quotations/${id}/request-revision`, { notes });
    return res.data?.data;
  },
  convertQuotationToOrder: async (id, payload) => {
    const res = await api.post(`/quotations/${id}/convert-to-order`, payload);
    return res.data?.data;
  },
  listAdminQuotations: async (params = {}) => {
    const res = await api.get('/admin/quotations', { params: cleanParams(params) });
    return res.data?.data;
  },
  respondQuotation: async (id, payload) => {
    const res = await api.post(`/admin/quotations/${id}/respond`, payload);
    return res.data?.data;
  },
  reviseQuotation: async (id, payload) => {
    const res = await api.post(`/admin/quotations/${id}/revise`, payload);
    return res.data?.data;
  },
  rejectAdminQuotation: async (id, reason) => {
    const res = await api.post(`/admin/quotations/${id}/reject`, { reason });
    return res.data?.data;
  },

  // Credit, Ledgers & Manual Payments
  listCreditAccounts: async (params = {}) => {
    const res = await api.get('/admin/credit', { params: cleanParams(params) });
    return res.data?.data;
  },
  configureCustomerCredit: async (customerId, payload) => {
    const res = await api.put(`/admin/credit/customers/${customerId}`, payload);
    return res.data?.data;
  },
  getAdminCustomerLedger: async (customerId) => {
    const res = await api.get(`/admin/ledgers/customers/${customerId}`);
    return res.data?.data;
  },
  searchAdminCustomerLedger: async (params = {}) => {
    const res = await api.get('/admin/ledgers/customers', { params: cleanParams(params) });
    return res.data?.data;
  },
  postCustomerAdjustment: async (customerId, payload) => {
    const res = await api.post(`/admin/ledgers/customers/${customerId}/adjustments`, payload);
    return res.data?.data;
  },
  reverseCustomerLedgerEntry: async (entryId, reason) => {
    const res = await api.post(`/admin/ledgers/customers/entries/${entryId}/reverse`, { reason });
    return res.data?.data;
  },
  getAdminSupplierLedger: async (supplierId) => {
    const res = await api.get(`/admin/ledgers/suppliers/${supplierId}`);
    return res.data?.data;
  },
  searchAdminSupplierLedger: async (params = {}) => {
    const res = await api.get('/admin/ledgers/suppliers', { params: cleanParams(params) });
    return res.data?.data;
  },
  postSupplierAdjustment: async (supplierId, payload) => {
    const res = await api.post(`/admin/ledgers/suppliers/${supplierId}/adjustments`, payload);
    return res.data?.data;
  },
  reverseSupplierLedgerEntry: async (entryId, reason) => {
    const res = await api.post(`/admin/ledgers/suppliers/entries/${entryId}/reverse`, { reason });
    return res.data?.data;
  },
  listPayments: async (params = {}) => {
    const res = await api.get('/admin/payments', { params: cleanParams(params) });
    return res.data?.data;
  },
  recordPayment: async (payload) => {
    const res = await api.post('/admin/payments', payload);
    return res.data?.data;
  },
  confirmPayment: async (id) => {
    const res = await api.post(`/admin/payments/${id}/confirm`);
    return res.data?.data;
  },
  reversePayment: async (id, reason) => {
    const res = await api.post(`/admin/payments/${id}/reverse`, { reason });
    return res.data?.data;
  },
  getAgingReport: async (partyType) => {
    const res = await api.get('/admin/payments/aging', { params: cleanParams({ partyType }) });
    return res.data?.data;
  },

  // Expenses
  listExpenseCategories: async (activeOnly = false) => {
    const res = await api.get('/admin/expenses/categories', { params: { activeOnly } });
    return res.data?.data || [];
  },
  listExpenses: async (params = {}) => {
    const res = await api.get('/admin/expenses', { params: cleanParams(params) });
    return res.data?.data;
  },
  createExpense: async (payload) => {
    const res = await api.post('/admin/expenses', payload);
    return res.data?.data;
  },
  approveExpense: async (id) => {
    const res = await api.post(`/admin/expenses/${id}/approve`);
    return res.data?.data;
  },
  rejectExpense: async (id, reason) => {
    const res = await api.post(`/admin/expenses/${id}/reject`, { reason });
    return res.data?.data;
  },
  reverseExpense: async (id, reason) => {
    const res = await api.post(`/admin/expenses/${id}/reverse`, { reason });
    return res.data?.data;
  },

  // Returns (Customer & Purchase) & Wastage Approval
  createCustomerReturn: async (payload) => {
    const res = await api.post('/returns', payload);
    return res.data?.data;
  },
  listMyReturns: async (params = {}) => {
    const res = await api.get('/returns/my', { params: cleanParams(params) });
    return res.data?.data;
  },
  listAdminCustomerReturns: async (params = {}) => {
    const res = await api.get('/admin/returns/customers', { params: cleanParams(params) });
    return res.data?.data;
  },
  approveCustomerReturn: async (id, notes) => {
    const res = await api.post(`/admin/returns/customers/${id}/approve`, null, { params: cleanParams({ notes }) });
    return res.data?.data;
  },
  rejectCustomerReturn: async (id, reason) => {
    const res = await api.post(`/admin/returns/customers/${id}/reject`, { reason });
    return res.data?.data;
  },
  inspectCustomerReturn: async (id, payload) => {
    const res = await api.post(`/admin/returns/customers/${id}/inspect`, payload);
    return res.data?.data;
  },
  listPurchaseReturns: async (params = {}) => {
    const res = await api.get('/admin/returns/purchases', { params: cleanParams(params) });
    return res.data?.data;
  },
  createPurchaseReturn: async (payload) => {
    const res = await api.post('/admin/returns/purchases', payload);
    return res.data?.data;
  },
  completePurchaseReturn: async (id) => {
    const res = await api.post(`/admin/returns/purchases/${id}/complete`);
    return res.data?.data;
  },

  // Customer Self Finance
  getMyCredit: async () => {
    const res = await api.get('/customer/credit');
    return res.data?.data;
  },
  getMyLedger: async () => {
    const res = await api.get('/customer/ledger');
    return res.data?.data;
  },
  getMyPayments: async (params = {}) => {
    const res = await api.get('/customer/payments', { params: cleanParams(params) });
    return res.data?.data;
  },

  // Supplier Self ERP
  getSupplierPurchases: async (params = {}) => {
    const res = await api.get('/supplier/purchase-orders', { params: cleanParams(params) });
    return res.data?.data;
  },
  getSupplierGoodsReceipts: async (params = {}) => {
    const res = await api.get('/supplier/goods-receipts', { params: cleanParams(params) });
    return res.data?.data;
  },
  getSupplierLedger: async () => {
    const res = await api.get('/supplier/ledger');
    return res.data?.data;
  },
  getSupplierPayments: async (params = {}) => {
    const res = await api.get('/supplier/payments', { params: cleanParams(params) });
    return res.data?.data;
  },
  getSupplierOwnPerformance: async () => {
    const res = await api.get('/supplier/performance');
    return res.data?.data;
  },

  // Order metadata & bulk
  updateOrderMetadata: async (orderId, payload) => {
    const res = await api.patch(`/admin/orders/${orderId}/metadata`, payload);
    return res.data?.data;
  },
  bulkUpdateOrderStatus: async (payload) => {
    const res = await api.post('/admin/orders/bulk-status', payload);
    return res.data?.data;
  },
};
