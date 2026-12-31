import api from './api';

export const userService = {
  async getCurrentUser() {
    const response = await api.get('/users/me');
    return response.data;
  },

  async getCustomerDashboard() {
    const response = await api.get('/customer/dashboard');
    return response.data;
  },

  async getSupplierDashboard() {
    const response = await api.get('/supplier/dashboard');
    return response.data;
  },

  async getDeliveryDashboard() {
    const response = await api.get('/delivery/dashboard');
    return response.data;
  },

  async getNotifications(page = 0, size = 10) {
    const response = await api.get('/notifications', { params: { page, size } });
    return response.data;
  },

  async getUnreadNotificationCount() {
    const response = await api.get('/notifications/unread-count');
    return response.data;
  },

  async markNotificationRead(id) {
    const response = await api.patch(`/notifications/${id}/read`);
    return response.data;
  },

  async markAllNotificationsRead() {
    const response = await api.patch('/notifications/read-all');
    return response.data;
  },
};
