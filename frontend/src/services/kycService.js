import api from './api';

export const kycService = {
  // Delivery Partner Self-Service Endpoints
  async getMyKycSummary() {
    const response = await api.get('/delivery-partner/kyc');
    return response.data?.data;
  },

  async listOwnDocuments() {
    const response = await api.get('/delivery-partner/kyc/documents');
    return response.data?.data || [];
  },

  async submitForVerification() {
    const response = await api.post('/delivery-partner/kyc/submit');
    return response.data?.data;
  },

  async getMyKycHistory() {
    const response = await api.get('/delivery-partner/kyc/history');
    return response.data?.data || [];
  },

  async saveDrivingLicence(payload) {
    const response = await api.put('/delivery-partner/kyc/driving-licence', payload);
    return response.data?.data;
  },

  async saveVehicleInsurance(payload) {
    const response = await api.put('/delivery-partner/kyc/vehicle-insurance', payload);
    return response.data?.data;
  },

  async saveVehicleProfile(payload) {
    const response = await api.put('/delivery-partner/kyc/vehicle-profile', payload);
    return response.data?.data;
  },

  // Admin & Super Admin KYC Endpoints
  async getDashboardStats() {
    const response = await api.get('/admin/delivery-partners/kyc/stats');
    return response.data?.data;
  },

  async listPartnerKyc({ filter = 'ALL', search = '', page = 0, size = 20 } = {}) {
    const response = await api.get('/admin/delivery-partners/kyc', {
      params: { filter, search: search || undefined, page, size },
    });
    return response.data?.data;
  },

  async getPartnerKycDossier(partnerId) {
    const response = await api.get(`/admin/delivery-partners/${partnerId}/kyc`);
    return response.data?.data;
  },

  async getPartnerKycHistory(partnerId) {
    const response = await api.get(`/admin/delivery-partners/${partnerId}/kyc/history`);
    return response.data?.data || [];
  },

  async approveDocument(documentId, reviewerNotes = '') {
    const response = await api.post(`/admin/kyc/documents/${documentId}/approve`, {
      reviewerNotes,
    });
    return response.data?.data;
  },

  async rejectDocument(documentId, reason, reviewerNotes = '') {
    const response = await api.post(`/admin/kyc/documents/${documentId}/reject`, {
      reason,
      reviewerNotes,
    });
    return response.data?.data;
  },

  async requestReplacement(documentId, reason, reviewerNotes = '') {
    const response = await api.post(`/admin/kyc/documents/${documentId}/request-replacement`, {
      reason,
      reviewerNotes,
    });
    return response.data?.data;
  },

  async listExpiringDocuments(withinDays = 30) {
    const response = await api.get('/admin/kyc/expiring-documents', {
      params: { withinDays },
    });
    return response.data?.data || [];
  },

  async getPolicy() {
    const response = await api.get('/admin/kyc/policy');
    return response.data?.data;
  },

  async updatePolicy(payload) {
    const response = await api.put('/admin/kyc/policy', payload);
    return response.data?.data;
  },

  async getAuditLogs(page = 0, size = 50) {
    const response = await api.get('/admin/kyc/audit-logs', { params: { page, size } });
    return response.data?.data || [];
  },

  async runExpiryCheckNow() {
    const response = await api.post('/admin/kyc/run-expiry-check');
    return response.data?.data;
  },
};
