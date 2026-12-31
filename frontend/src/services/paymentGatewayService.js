import api from './api';

const cleanParams = (params = {}) =>
  Object.fromEntries(
    Object.entries(params).filter(([, v]) => v !== '' && v !== null && v !== undefined)
  );

export const paymentGatewayService = {
  createRazorpayOrder: async (orderId) => {
    const res = await api.post('/payments/razorpay/create-order', { orderId });
    return res.data?.data;
  },
  verifyRazorpayPayment: async (payload) => {
    const res = await api.post('/payments/razorpay/verify', payload);
    return res.data?.data;
  },
  retryPayment: async (paymentId) => {
    const res = await api.post(`/payments/${paymentId}/retry`);
    return res.data?.data;
  },
  getPaymentStatus: async (paymentId) => {
    const res = await api.get(`/payments/${paymentId}/status`);
    return res.data?.data;
  },
  getMyPayments: async (params = {}) => {
    const res = await api.get('/payments/my', { params: cleanParams(params) });
    return res.data?.data;
  },
  getOrderPayments: async (orderId) => {
    const res = await api.get(`/orders/${orderId}/payments`);
    return res.data?.data || [];
  },

  // Admin gateway payment & reconciliation
  getAdminGatewayPayments: async (params = {}) => {
    const res = await api.get('/admin/payments/gateway', { params: cleanParams(params) });
    return res.data?.data;
  },
  getAdminPaymentSummary: async () => {
    const res = await api.get('/admin/payments/summary');
    return res.data?.data;
  },
  reconcilePayment: async (paymentId) => {
    const res = await api.post(`/admin/payments/${paymentId}/reconcile`);
    return res.data?.data;
  },
  getReconciliationLogs: async (params = {}) => {
    const res = await api.get('/admin/payments/reconciliation', { params: cleanParams(params) });
    return res.data?.data;
  },

  // Refunds
  requestRefund: async (payload) => {
    const res = await api.post('/refunds', payload);
    return res.data?.data;
  },
  getMyRefunds: async (params = {}) => {
    const res = await api.get('/refunds/my', { params: cleanParams(params) });
    return res.data?.data;
  },
  getAdminRefunds: async (params = {}) => {
    const res = await api.get('/admin/refunds', { params: cleanParams(params) });
    return res.data?.data;
  },
  approveRefund: async (id, notes = '') => {
    const res = await api.post(`/admin/refunds/${id}/approve`, { notes });
    return res.data?.data;
  },
  rejectRefund: async (id, reason = '') => {
    const res = await api.post(`/admin/refunds/${id}/reject`, { reason });
    return res.data?.data;
  },
  processRefund: async (id) => {
    const res = await api.post(`/admin/refunds/${id}/process`);
    return res.data?.data;
  },
};
