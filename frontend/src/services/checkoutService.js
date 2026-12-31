import api from './api';

export const checkoutService = {
  async generateQuote(payload) {
    const response = await api.post('/checkout/quote', payload);
    return response.data?.data;
  },

  async getQuote(quoteToken) {
    const response = await api.get(`/checkout/quote/${encodeURIComponent(quoteToken)}`);
    return response.data?.data;
  },

  async placeOrder(payload) {
    const response = await api.post('/orders', payload);
    return response.data?.data;
  },
};
