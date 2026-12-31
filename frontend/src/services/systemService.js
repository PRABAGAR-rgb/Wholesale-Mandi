import api from './api';

export const systemService = {
  getPublicMaintenanceStatus: () => api.get('/public/maintenance-status').then((r) => r.data.data),
  getPublicBusinessInfo: () => api.get('/public/business-info').then((r) => r.data.data),

  getSystemOverview: () => api.get('/super-admin/system/overview').then((r) => r.data.data),
  toggleMaintenance: (payload) => api.post('/super-admin/system/maintenance', payload).then((r) => r.data.data),

  getMfaStatus: () => api.get('/account/mfa/status').then((r) => r.data.data),
  enrollMfa: () => api.post('/account/mfa/enroll').then((r) => r.data.data),
  confirmMfa: (code) => api.post('/account/mfa/confirm', { code }).then((r) => r.data.data),
  disableMfa: (code) => api.post('/account/mfa/disable', { code }).then((r) => r.data.data),

  exportPersonalData: () => api.get('/account/privacy/export-data').then((r) => r.data.data),
  getMyPrivacyRequests: () => api.get('/account/privacy/requests').then((r) => r.data.data),
  submitPrivacyRequest: (payload) => api.post('/account/privacy/requests', payload).then((r) => r.data.data),

  getAdminPrivacyRequests: () => api.get('/admin/privacy-requests').then((r) => r.data.data),
  processAdminPrivacyRequest: (id, payload) =>
    api.post(`/admin/privacy-requests/${id}/process`, payload).then((r) => r.data.data),
};
