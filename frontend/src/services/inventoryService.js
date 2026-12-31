import api from './api';

function cleanParams(params = {}) {
  return Object.fromEntries(
    Object.entries(params).filter(([, v]) => v !== '' && v !== null && v !== undefined)
  );
}

export const inventoryService = {
  // ---- Products (Admin or Supplier scoped) ----
  async listManagedProducts(scope = 'admin', params = {}) {
    const prefix = scope === 'supplier' ? '/supplier' : '/admin';
    const response = await api.get(`${prefix}/products`, { params: cleanParams(params) });
    return response.data?.data;
  },

  async getManagedProduct(scope = 'admin', id) {
    const prefix = scope === 'supplier' ? '/supplier' : '/admin';
    const response = await api.get(`${prefix}/products/${id}`);
    return response.data?.data;
  },

  async createManagedProduct(scope = 'admin', payload) {
    const prefix = scope === 'supplier' ? '/supplier' : '/admin';
    const response = await api.post(`${prefix}/products`, payload);
    return response.data?.data;
  },

  async updateManagedProduct(scope = 'admin', id, payload) {
    const prefix = scope === 'supplier' ? '/supplier' : '/admin';
    const response = await api.put(`${prefix}/products/${id}`, payload);
    return response.data?.data;
  },

  async updateProductStatus(scope = 'admin', id, status, reason = '') {
    const prefix = scope === 'supplier' ? '/supplier' : '/admin';
    const response = await api.patch(`${prefix}/products/${id}/status`, { status, reason });
    return response.data?.data;
  },

  async submitProductForApproval(id) {
    const response = await api.post(`/supplier/products/${id}/submit`);
    return response.data?.data;
  },

  async approveProduct(id, { reason = '', activateOnApproval = true } = {}) {
    const response = await api.post(`/admin/products/${id}/approve`, {
      reason,
      activateOnApproval,
    });
    return response.data?.data;
  },

  async rejectProduct(id, reason) {
    const response = await api.post(`/admin/products/${id}/reject`, { reason });
    return response.data?.data;
  },

  async listApprovedSuppliers() {
    const response = await api.get('/admin/products/suppliers');
    return response.data?.data || [];
  },

  // ---- Product Images ----
  async uploadProductImage(scope = 'admin', productId, file, { altText = '', primary = false } = {}) {
    const prefix = scope === 'supplier' ? '/supplier' : '/admin';
    const formData = new FormData();
    formData.append('file', file);
    if (altText) formData.append('altText', altText);
    formData.append('primary', String(primary));
    const response = await api.post(`${prefix}/products/${productId}/images`, formData, {
      headers: { 'Content-Type': 'multipart/form-data' },
    });
    return response.data?.data;
  },

  async reorderProductImages(scope = 'admin', productId, orderedImageIds, primaryImageId) {
    const prefix = scope === 'supplier' ? '/supplier' : '/admin';
    const response = await api.patch(`${prefix}/products/${productId}/images/order`, {
      orderedImageIds,
      primaryImageId,
    });
    return response.data?.data || [];
  },

  async deleteProductImage(scope = 'admin', productId, imageId) {
    const prefix = scope === 'supplier' ? '/supplier' : '/admin';
    const response = await api.delete(`${prefix}/products/${productId}/images/${imageId}`);
    return response.data;
  },

  // ---- Inventory, Batches, Movements, Alerts & Wastage ----
  async listInventory(scope = 'admin', params = {}) {
    const prefix = scope === 'supplier' ? '/supplier' : '/admin';
    const response = await api.get(`${prefix}/inventory`, { params: cleanParams(params) });
    return response.data?.data;
  },

  async listBatches(scope = 'admin', params = {}) {
    const prefix = scope === 'supplier' ? '/supplier' : '/admin';
    const response = await api.get(`${prefix}/inventory/batches`, { params: cleanParams(params) });
    return response.data?.data;
  },

  async receiveStock(scope = 'admin', payload) {
    const url = scope === 'supplier' ? '/supplier/inventory/stock-in' : '/admin/inventory/stock-in';
    const response = await api.post(url, payload);
    return response.data?.data;
  },

  async adjustStock(scope = 'admin', payload) {
    const prefix = scope === 'supplier' ? '/supplier' : '/admin';
    const response = await api.post(`${prefix}/inventory/adjustments`, payload);
    return response.data?.data;
  },

  async listMovements(scope = 'admin', params = {}) {
    const prefix = scope === 'supplier' ? '/supplier' : '/admin';
    const response = await api.get(`${prefix}/inventory/movements`, { params: cleanParams(params) });
    return response.data?.data;
  },

  async listExpiringBatches(params = {}) {
    const response = await api.get('/admin/inventory/expiring', { params: cleanParams(params) });
    return response.data?.data || [];
  },

  async triggerExpirySweep() {
    const response = await api.post('/admin/inventory/expiry-sweep');
    return response.data?.data;
  },

  async listAlerts(scope = 'admin', params = {}) {
    const prefix = scope === 'supplier' ? '/supplier' : '/admin';
    const response = await api.get(`${prefix}/inventory/alerts`, { params: cleanParams(params) });
    return response.data?.data;
  },

  async updateAlertStatus(scope = 'admin', id, status) {
    const prefix = scope === 'supplier' ? '/supplier' : '/admin';
    const response = await api.patch(`${prefix}/inventory/alerts/${id}`, null, {
      params: { status },
    });
    return response.data?.data;
  },

  async recordWastage(scope = 'admin', payload) {
    const prefix = scope === 'supplier' ? '/supplier' : '/admin';
    const response = await api.post(`${prefix}/inventory/wastage`, payload);
    return response.data?.data;
  },

  async listWastage(scope = 'admin', params = {}) {
    const prefix = scope === 'supplier' ? '/supplier' : '/admin';
    const response = await api.get(`${prefix}/inventory/wastage`, { params: cleanParams(params) });
    return response.data?.data;
  },

  async approveWastage(id, notes = '') {
    const response = await api.post(`/admin/inventory/wastage/${id}/approve`, null, {
      params: cleanParams({ notes }),
    });
    return response.data?.data;
  },

  async rejectWastage(id, notes = '') {
    const response = await api.post(`/admin/inventory/wastage/${id}/reject`, null, {
      params: cleanParams({ notes }),
    });
    return response.data?.data;
  },
};
