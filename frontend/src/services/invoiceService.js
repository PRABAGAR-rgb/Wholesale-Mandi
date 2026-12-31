import api from './api';

const cleanParams = (params = {}) =>
  Object.fromEntries(
    Object.entries(params).filter(([, v]) => v !== '' && v !== null && v !== undefined)
  );

export const invoiceService = {
  getMyInvoices: async (params = {}) => {
    const res = await api.get('/invoices/my', { params: cleanParams(params) });
    return res.data?.data;
  },
  getInvoiceById: async (id) => {
    const res = await api.get(`/invoices/${id}`);
    return res.data?.data;
  },
  getInvoiceByOrder: async (orderId) => {
    const res = await api.get(`/orders/${orderId}/invoice`);
    return res.data?.data;
  },
  downloadInvoicePdf: async (id) => {
    const res = await api.get(`/invoices/${id}/download`, { responseType: 'blob' });
    return res.data;
  },
  emailInvoice: async (id) => {
    const res = await api.post(`/invoices/${id}/email`);
    return res.data;
  },
  getMyCreditNotes: async () => {
    const res = await api.get('/invoices/credit-notes/my');
    return res.data?.data || [];
  },

  // Admin invoices & tax settings
  getAdminInvoices: async (params = {}) => {
    const res = await api.get('/admin/invoices', { params: cleanParams(params) });
    return res.data?.data;
  },
  generateInvoiceForOrder: async (orderId) => {
    const res = await api.post(`/admin/invoices/generate/${orderId}`);
    return res.data?.data;
  },
  createCreditNote: async (invoiceId, payload) => {
    const res = await api.post(`/admin/invoices/${invoiceId}/credit-notes`, payload);
    return res.data?.data;
  },
  getAdminCreditNotes: async (params = {}) => {
    const res = await api.get('/admin/invoices/credit-notes', { params: cleanParams(params) });
    return res.data?.data;
  },
  getTaxSettings: async () => {
    const res = await api.get('/admin/tax-settings');
    return res.data?.data;
  },
  updateTaxSettings: async (payload) => {
    const res = await api.put('/super-admin/tax-settings', payload);
    return res.data?.data;
  },
  getProductTaxRates: async (productId) => {
    const res = await api.get(`/admin/tax-rates/${productId}`);
    return res.data?.data || [];
  },
  configureProductTaxRate: async (payload) => {
    const res = await api.post('/admin/tax-rates', payload);
    return res.data?.data;
  },
};
