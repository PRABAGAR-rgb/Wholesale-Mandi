import api from './api';

export const emailService = {
  async verifyOtp({ email, otp, token }) {
    const response = await api.post('/auth/email/verify', { email, otp, token });
    return response.data;
  },

  async resendOtp(email) {
    const response = await api.post('/auth/email/resend', { email });
    return response.data;
  },

  async getNotificationPreferences(signal) {
    const response = await api.get('/account/notification-preferences', { signal });
    return response.data;
  },

  async updateNotificationPreferences(payload) {
    const response = await api.patch('/account/notification-preferences', payload);
    return response.data;
  },

  async changeAccountPassword(payload) {
    const response = await api.post('/account/change-password', payload);
    return response.data;
  },

  async getEmailStatus(signal, testConnection = false) {
    const response = await api.get('/super-admin/email/status', {
      params: testConnection ? { testConnection: true } : undefined,
      signal,
    });
    return response.data;
  },

  async testSmtpConnection() {
    const response = await api.post('/super-admin/email/test-connection');
    return response.data;
  },

  async getEmailStatistics(signal) {
    const response = await api.get('/super-admin/email/statistics', { signal });
    return response.data;
  },

  async getEmailLogs(params = {}, signal) {
    const cleanParams = Object.fromEntries(
      Object.entries(params).filter(([, val]) => val !== undefined && val !== null && val !== '')
    );
    const response = await api.get('/super-admin/email/logs', { params: cleanParams, signal });
    return response.data;
  },

  async sendTestEmail(payload) {
    const response = await api.post('/super-admin/email/test', payload);
    return response.data;
  },

  async retryEmailLog(logId) {
    const response = await api.post(`/super-admin/email/logs/${logId}/retry`);
    return response.data;
  },
};
