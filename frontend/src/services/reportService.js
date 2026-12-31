import api from './api';

export const reportService = {
  async getInventoryDashboard(params = {}) {
    const response = await api.get('/admin/reports/inventory/dashboard', { params });
    return response.data?.data;
  },

  async exportInventoryCsv(params = {}) {
    const response = await api.get('/admin/reports/inventory/export', {
      params,
      responseType: 'blob',
    });
    return response.data;
  },

  // Phase 9 BI Report Center
  getTemplates: () => api.get('/admin/reports/templates').then((r) => r.data.data),
  getJobs: () => api.get('/admin/reports/jobs').then((r) => r.data.data),
  async generateAndDownloadReport(payload) {
    const response = await api.post('/admin/reports/generate', payload, {
      responseType: 'blob',
    });
    return response;
  },
  async downloadReportByJobId(id) {
    const response = await api.get(`/admin/reports/jobs/${id}/download`, {
      responseType: 'blob',
    });
    return response;
  },
  getSchedules: () => api.get('/admin/reports/schedules').then((r) => r.data.data),
  createSchedule: (payload) => api.post('/admin/reports/schedules', payload).then((r) => r.data.data),
  toggleSchedule: (id, enabled) =>
    api.post(`/admin/reports/schedules/${id}/toggle`, null, { params: { enabled } }).then((r) => r.data.data),
  runScheduleNow: (id) => api.post(`/admin/reports/schedules/${id}/run-now`).then((r) => r.data.data),
  getExecutionHistory: () => api.get('/admin/reports/executions').then((r) => r.data.data),
};
