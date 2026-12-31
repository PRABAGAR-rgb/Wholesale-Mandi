import api from './api';

export const deliveryService = {
  async checkServiceability({ postalCode, subtotal, deliveryDate }, signal) {
    const params = { postalCode };
    if (subtotal !== undefined && subtotal !== null) params.subtotal = subtotal;
    if (deliveryDate) params.deliveryDate = deliveryDate;
    const response = await api.get('/delivery-zones/serviceability', { params, signal });
    return response.data?.data;
  },

  async getSlotsForDate(deliveryDate, signal) {
    const params = deliveryDate ? { deliveryDate } : {};
    const response = await api.get('/delivery-zones/slots', { params, signal });
    return response.data?.data || [];
  },

  async listActiveZones(signal) {
    const response = await api.get('/delivery-zones', { signal });
    return response.data?.data || [];
  },

  // Admin zone & slot management
  async listAllZonesAdmin(signal) {
    const response = await api.get('/admin/delivery-zones', { signal });
    return response.data?.data || [];
  },

  async createZoneAdmin(payload) {
    const response = await api.post('/admin/delivery-zones', payload);
    return response.data?.data;
  },

  async updateZoneAdmin(id, payload) {
    const response = await api.put(`/admin/delivery-zones/${id}`, payload);
    return response.data?.data;
  },

  async toggleZoneStatusAdmin(id, active) {
    const response = await api.patch(`/admin/delivery-zones/${id}/status`, { active });
    return response.data?.data;
  },

  async listAllSlotsAdmin(signal) {
    const response = await api.get('/admin/delivery-zones/slots', { signal });
    return response.data?.data || [];
  },

  async createSlotAdmin(payload) {
    const response = await api.post('/admin/delivery-zones/slots', payload);
    return response.data?.data;
  },

  async updateSlotAdmin(id, payload) {
    const response = await api.put(`/admin/delivery-zones/slots/${id}`, payload);
    return response.data?.data;
  },
};
