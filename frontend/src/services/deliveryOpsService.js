import api from './api';

const cleanParams = (params = {}) =>
  Object.fromEntries(
    Object.entries(params).filter(([, v]) => v !== '' && v !== null && v !== undefined)
  );

export const deliveryOpsService = {
  // Public & Customer Tracking
  calculateCharge: async (payload) => {
    const res = await api.post('/delivery/calculate-charge', payload);
    return res.data?.data;
  },
  getOrderTracking: async (orderId) => {
    const res = await api.get(`/orders/${orderId}/tracking`);
    return res.data?.data;
  },
  trackByOrderNumber: async (orderNumber) => {
    const res = await api.get(`/orders/track/${encodeURIComponent(orderNumber)}`);
    return res.data?.data;
  },
  generateCustomerDeliveryOtp: async (orderId) => {
    const res = await api.post(`/orders/${orderId}/delivery-otp/generate`);
    return res.data?.data;
  },

  // Admin Delivery Management
  getAdminDeliveries: async (params = {}) => {
    const res = await api.get('/admin/deliveries', { params: cleanParams(params) });
    return res.data?.data;
  },
  getAdminDeliveryDetails: async (id) => {
    const res = await api.get(`/admin/deliveries/${id}`);
    return res.data?.data;
  },
  createDeliveryForOrder: async (orderId) => {
    const res = await api.post(`/admin/deliveries/order/${orderId}/create`);
    return res.data?.data;
  },
  assignDeliveryPartner: async (deliveryId, payload) => {
    const res = await api.post(`/admin/deliveries/${deliveryId}/assign`, payload);
    return res.data?.data;
  },
  rescheduleDelivery: async (deliveryId, payload) => {
    const res = await api.post(`/admin/deliveries/${deliveryId}/reschedule`, payload);
    return res.data?.data;
  },
  adminOverrideComplete: async (deliveryId, payload) => {
    const res = await api.post(`/admin/deliveries/${deliveryId}/admin-override-complete`, payload);
    return res.data?.data;
  },
  getDeliveryReports: async () => {
    const res = await api.get('/admin/deliveries/reports');
    return res.data?.data;
  },
  getPartners: async (params = {}) => {
    const res = await api.get('/admin/delivery-partners', { params: cleanParams(params) });
    return res.data?.data;
  },
  getAvailablePartners: async () => {
    const res = await api.get('/admin/delivery-partners/available');
    return res.data?.data || [];
  },
  updateAdminPartnerProfile: async (profileId, payload) => {
    const res = await api.patch(`/admin/delivery-partners/${profileId}`, payload);
    return res.data?.data;
  },

  // Admin COD Settlements
  getUnsettledCodCollections: async (partnerId) => {
    const res = await api.get('/admin/cod-collections/unsettled', { params: cleanParams({ partnerId }) });
    return res.data?.data || [];
  },
  getCodSettlements: async (params = {}) => {
    const res = await api.get('/admin/cod-settlements', { params: cleanParams(params) });
    return res.data?.data;
  },
  createCodSettlement: async (payload) => {
    const res = await api.post('/admin/cod-settlements', payload);
    return res.data?.data;
  },

  // Delivery Partner Operations
  getMyPartnerProfile: async () => {
    const res = await api.get('/delivery-partner/profile');
    return res.data?.data;
  },
  updateMyPartnerProfile: async (payload) => {
    const res = await api.put('/delivery-partner/profile', payload);
    return res.data?.data;
  },
  getMyDeliveries: async (params = {}) => {
    const res = await api.get('/delivery-partner/deliveries', { params: cleanParams(params) });
    return res.data?.data;
  },
  getMyDeliveryDetails: async (id) => {
    const res = await api.get(`/delivery-partner/deliveries/${id}`);
    return res.data?.data;
  },
  updateDeliveryStatus: async (id, payload) => {
    const res = await api.post(`/delivery-partner/deliveries/${id}/status`, payload);
    return res.data?.data;
  },
  submitPartnerLocation: async (id, payload) => {
    const res = await api.post(`/delivery-partner/deliveries/${id}/location`, payload);
    return res.data?.data;
  },
  verifyDeliveryOtp: async (id, payload) => {
    const res = await api.post(`/delivery-partner/deliveries/${id}/verify-otp`, payload);
    return res.data?.data;
  },
  recordCodCollection: async (id, payload) => {
    const res = await api.post(`/delivery-partner/deliveries/${id}/collect-cod`, payload);
    return res.data?.data;
  },
  getMyCodCollections: async (params = {}) => {
    const res = await api.get('/delivery-partner/cod-collections', { params: cleanParams(params) });
    return res.data?.data;
  },
  getMyCodSettlements: async (params = {}) => {
    const res = await api.get('/delivery-partner/cod-settlements', { params: cleanParams(params) });
    return res.data?.data;
  },

  // Delivery Partner Reports & Exports
  getMyDeliveryReport: async (params = {}) => {
    const res = await api.get('/delivery-partner/reports', { params: cleanParams(params) });
    return res.data?.data;
  },
  exportMyDeliveryReport: async (params = {}) => {
    const res = await api.get('/delivery-partner/reports/export', {
      params: cleanParams(params),
      responseType: 'blob',
    });
    return res;
  },
  recordMyPrintAudit: async (params = {}) => {
    const res = await api.post('/delivery-partner/reports/print-audit', null, {
      params: cleanParams(params),
    });
    return res.data;
  },

  // Admin Delivery Partner Reports Review & Audit Trail
  getAdminDeliveryPartnerReport: async (partnerProfileId, params = {}) => {
    const res = await api.get(`/admin/delivery-reports/partner/${partnerProfileId}`, {
      params: cleanParams(params),
    });
    return res.data?.data;
  },
  exportAdminDeliveryPartnerReport: async (partnerProfileId, params = {}) => {
    const res = await api.get(`/admin/delivery-reports/partner/${partnerProfileId}/export`, {
      params: cleanParams(params),
      responseType: 'blob',
    });
    return res;
  },
  getDeliveryReportAuditLogs: async (params = {}) => {
    const res = await api.get('/admin/delivery-reports/audit-logs', {
      params: cleanParams(params),
    });
    return res.data?.data;
  },
};
