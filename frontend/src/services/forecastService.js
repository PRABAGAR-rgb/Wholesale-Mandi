import api from './api';

export const forecastService = {
  getDemandForecasts: (horizonDays = 7) =>
    api.get('/admin/forecasts/demand', { params: { horizonDays } }).then((r) => r.data.data),
  generateDemandForecasts: (horizonDays = 7) =>
    api.post('/admin/forecasts/demand/generate', null, { params: { horizonDays } }).then((r) => r.data.data),
  getPriceForecasts: (horizonDays = 7) =>
    api.get('/admin/forecasts/prices', { params: { horizonDays } }).then((r) => r.data.data),
  generatePriceForecasts: (horizonDays = 7) =>
    api.post('/admin/forecasts/prices/generate', null, { params: { horizonDays } }).then((r) => r.data.data),
  getAccuracyMetrics: () => api.get('/admin/forecasts/accuracy').then((r) => r.data.data),

  getReplenishment: () => api.get('/admin/intelligence/replenishment').then((r) => r.data.data),
  generateReplenishment: () => api.post('/admin/intelligence/replenishment/generate').then((r) => r.data.data),
  approveReplenishment: (id, payload) =>
    api.post(`/admin/intelligence/replenishment/${id}/approve`, payload || {}).then((r) => r.data.data),
  rejectReplenishment: (id, payload) =>
    api.post(`/admin/intelligence/replenishment/${id}/reject`, payload || {}).then((r) => r.data.data),

  getInventoryRisk: () => api.get('/admin/intelligence/inventory-risk').then((r) => r.data.data),
  scanInventoryRisk: () => api.post('/admin/intelligence/inventory-risk/scan').then((r) => r.data.data),

  getAnomalies: () => api.get('/admin/intelligence/anomalies').then((r) => r.data.data),
  getAlerts: (status) =>
    api.get('/admin/intelligence/alerts', { params: status ? { status } : {} }).then((r) => r.data.data),
  scanAlerts: () => api.post('/admin/intelligence/alerts/scan').then((r) => r.data.data),
  acknowledgeAlert: (id, notes) =>
    api.post(`/admin/intelligence/alerts/${id}/acknowledge`, { notes }).then((r) => r.data.data),
  resolveAlert: (id, notes) =>
    api.post(`/admin/intelligence/alerts/${id}/resolve`, { notes }).then((r) => r.data.data),
  dismissAlert: (id, notes) =>
    api.post(`/admin/intelligence/alerts/${id}/dismiss`, { notes }).then((r) => r.data.data),
};
