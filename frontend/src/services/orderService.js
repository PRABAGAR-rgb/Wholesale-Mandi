import api from './api';

function cleanParams(params = {}) {
  return Object.fromEntries(
    Object.entries(params).filter(([, v]) => v !== '' && v !== null && v !== undefined)
  );
}

export const orderService = {
  // Customer order workflows
  async getMyOrders(params = {}, signal) {
    const response = await api.get('/orders', { params: cleanParams(params), signal });
    return response.data?.data;
  },

  async getMyOrderDetails(orderNumber, signal) {
    const response = await api.get(`/orders/${encodeURIComponent(orderNumber)}`, { signal });
    return response.data?.data;
  },

  async cancelMyOrder(orderNumber, payload) {
    const response = await api.post(`/orders/${encodeURIComponent(orderNumber)}/cancel`, payload);
    return response.data?.data;
  },

  async reorder(orderNumber) {
    const response = await api.post(`/orders/${encodeURIComponent(orderNumber)}/reorder`);
    return response.data?.data;
  },

  // Admin order workflows & analytics
  async searchOrdersAdmin(params = {}, signal) {
    const response = await api.get('/admin/orders', { params: cleanParams(params), signal });
    return response.data?.data;
  },

  async getOrderDetailsAdmin(orderId, signal) {
    const response = await api.get(`/admin/orders/${orderId}`, { signal });
    return response.data?.data;
  },

  async updateOrderStatusAdmin(orderId, payload) {
    const response = await api.patch(`/admin/orders/${orderId}/status`, payload);
    return response.data?.data;
  },

  async updateCodPaymentStatusAdmin(orderId, payload) {
    const response = await api.patch(`/admin/orders/${orderId}/payment-status`, payload);
    return response.data?.data;
  },

  async getOrderReportAdmin(params = {}, signal) {
    const response = await api.get('/admin/order-reports', { params: cleanParams(params), signal });
    return response.data?.data;
  },

  async downloadOrderReportCsvAdmin(params = {}) {
    const response = await api.get('/admin/order-reports/export', {
      params: cleanParams(params),
      responseType: 'blob',
    });
    return response.data;
  },

  async downloadFilteredOrdersCsvAdmin(params = {}) {
    const response = await api.get('/admin/orders/export', {
      params: cleanParams(params),
      responseType: 'blob',
    });
    return response.data;
  },

  async updateOrderMetadataAdmin(orderId, payload) {
    const response = await api.patch(`/admin/orders/${orderId}/metadata`, payload);
    return response.data?.data;
  },

  async bulkUpdateOrderStatusAdmin(payload) {
    const response = await api.post('/admin/orders/bulk-status', payload);
    return response.data?.data;
  },

  // Supplier order fulfillments
  async getSupplierOrders(params = {}, signal) {
    const response = await api.get('/supplier/orders', { params: cleanParams(params), signal });
    return response.data?.data;
  },

  async getSupplierOrderDetails(fulfillmentId, signal) {
    const response = await api.get(`/supplier/orders/${fulfillmentId}`, { signal });
    return response.data?.data;
  },

  async updateSupplierOrderStatus(fulfillmentId, payload) {
    const response = await api.patch(`/supplier/orders/${fulfillmentId}/status`, payload);
    return response.data?.data;
  },
};
