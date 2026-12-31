import api from './api';

export const addressService = {
  async listAddresses() {
    const response = await api.get('/addresses');
    return response.data;
  },

  async createAddress(payload) {
    const response = await api.post('/addresses', payload);
    return response.data;
  },

  async updateAddress(id, payload) {
    const response = await api.put(`/addresses/${id}`, payload);
    return response.data;
  },

  async deleteAddress(id) {
    const response = await api.delete(`/addresses/${id}`);
    return response.data;
  },

  async setDefaultAddress(id) {
    const response = await api.patch(`/addresses/${id}/default`);
    return response.data;
  },
};
