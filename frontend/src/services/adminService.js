import api from './api';

export const adminService = {
  async getAdminDashboard() {
    const response = await api.get('/admin/dashboard');
    return response.data;
  },

  async getUsers({ search, accountStatus, role, page = 0, size = 15 } = {}) {
    const params = { page, size };
    if (search) params.search = search;
    if (accountStatus) params.accountStatus = accountStatus;
    if (role) params.role = role;
    const response = await api.get('/admin/users', { params });
    return response.data;
  },

  async updateUserStatus(userId, payload) {
    const response = await api.patch(`/admin/users/${userId}/status`, payload);
    return response.data;
  },

  async getPendingSuppliers(page = 0, size = 15) {
    const response = await api.get('/admin/suppliers/pending', { params: { page, size } });
    return response.data;
  },

  async approveSupplier(supplierProfileId, reason) {
    const response = await api.patch(`/admin/suppliers/${supplierProfileId}/approve`, { reason });
    return response.data;
  },

  async rejectSupplier(supplierProfileId, reason) {
    const response = await api.patch(`/admin/suppliers/${supplierProfileId}/reject`, { reason });
    return response.data;
  },

  async getPendingDeliveryPartners(page = 0, size = 15) {
    const response = await api.get('/admin/delivery-partners/pending', { params: { page, size } });
    return response.data;
  },

  async approveDeliveryPartner(profileId, reason) {
    const response = await api.patch(`/admin/delivery-partners/${profileId}/approve`, { reason });
    return response.data;
  },

  async rejectDeliveryPartner(profileId, reason) {
    const response = await api.patch(`/admin/delivery-partners/${profileId}/reject`, { reason });
    return response.data;
  },

  // Super Admin APIs
  async getSuperAdminDashboard() {
    const response = await api.get('/super-admin/dashboard');
    return response.data;
  },

  async listAdmins(page = 0, size = 20) {
    const response = await api.get('/super-admin/admins', { params: { page, size } });
    return response.data;
  },

  async inviteAdmin(payload) {
    const response = await api.post('/super-admin/admins', payload);
    return response.data;
  },

  async updateAdminStatus(id, payload) {
    const response = await api.patch(`/super-admin/admins/${id}/status`, payload);
    return response.data;
  },

  async getAuditLogs({ eventType, userId, fromDate, toDate, page = 0, size = 25 } = {}) {
    const params = { page, size };
    if (eventType) params.eventType = eventType;
    if (userId) params.userId = userId;
    if (fromDate) params.fromDate = fromDate;
    if (toDate) params.toDate = toDate;
    const response = await api.get('/super-admin/audit-logs', { params });
    return response.data;
  },
};
