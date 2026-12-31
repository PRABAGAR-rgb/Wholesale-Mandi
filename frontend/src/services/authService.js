import api, { refreshCsrfToken, refreshTabSession } from './api';
import { getTabId } from '../utils/tabSession';

export const authService = {
  async login(credentials) {
    const payload = {
      ...credentials,
      clientInstanceId: getTabId(),
    };
    const response = await api.post('/auth/login', payload);
    return response.data;
  },

  async registerCustomer(payload) {
    const response = await api.post('/auth/register/customer', payload);
    return response.data;
  },

  async registerSupplier(payload) {
    const response = await api.post('/auth/register/supplier', payload);
    return response.data;
  },

  async registerDeliveryPartner(payload) {
    const response = await api.post('/auth/register/delivery-partner', payload);
    return response.data;
  },

  async refresh() {
    return refreshTabSession();
  },

  async getMe() {
    const response = await api.get('/auth/me');
    return response.data;
  },

  async logout() {
    await refreshCsrfToken();
    const response = await api.post('/auth/logout', {});
    return response.data;
  },

  async logoutAll() {
    await refreshCsrfToken();
    const response = await api.post('/auth/logout-all', {});
    return response.data;
  },

  async getSessions() {
    const response = await api.get('/auth/sessions');
    return response.data;
  },

  async revokeSession(id) {
    const response = await api.delete(`/auth/sessions/${encodeURIComponent(id)}`);
    return response.data;
  },

  async verifyEmail(token) {
    const response = await api.post('/auth/verify-email', { token });
    return response.data;
  },

  async resendVerification(email) {
    const response = await api.post('/auth/resend-verification', { email });
    return response.data;
  },

  async forgotPassword(email) {
    const response = await api.post('/auth/forgot-password', { email });
    return response.data;
  },

  async resetPassword(payload) {
    const response = await api.post('/auth/reset-password', payload);
    return response.data;
  },

  async changePassword(payload) {
    const response = await api.post('/auth/change-password', payload);
    return response.data;
  },
};
