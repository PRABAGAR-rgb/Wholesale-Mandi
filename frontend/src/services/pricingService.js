import api from './api';

export const pricingService = {
  async getTodayAdminPrices(params = {}) {
    const response = await api.get('/admin/prices/today', { params });
    return response.data?.data || [];
  },

  async updateProductPrice(scope = 'admin', productId, payload) {
    const prefix = scope === 'supplier' ? '/supplier' : '/admin';
    const response = await api.post(`${prefix}/products/${productId}/prices`, payload);
    return response.data?.data;
  },

  async bulkUpdateAdminPrices(payload) {
    const response = await api.post('/admin/prices/bulk', payload);
    return response.data?.data || [];
  },

  async getPriceHistory(scope = 'admin', productId, params = {}) {
    const prefix = scope === 'supplier' ? '/supplier' : '/admin';
    const response = await api.get(`${prefix}/products/${productId}/price-history`, { params });
    return response.data?.data;
  },

  async getBulkPricingTiers(scope = 'admin', productId) {
    const prefix = scope === 'supplier' ? '/supplier' : '/admin';
    const response = await api.get(`${prefix}/products/${productId}/bulk-pricing`);
    return response.data?.data || [];
  },

  async replaceBulkPricingTiers(scope = 'admin', productId, tiers) {
    const prefix = scope === 'supplier' ? '/supplier' : '/admin';
    const response = await api.put(`${prefix}/products/${productId}/bulk-pricing`, tiers);
    return response.data?.data || [];
  },
};
