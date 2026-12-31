import api from './api';

export const cartService = {
  async getCart(signal) {
    const response = await api.get('/cart', { signal });
    return response.data?.data;
  },

  async addItem(payload) {
    const response = await api.post('/cart/items', payload);
    return response.data?.data;
  },

  async updateQuantity(productId, quantity) {
    const response = await api.put(`/cart/items/${productId}`, { quantity });
    return response.data?.data;
  },

  async removeItem(productId) {
    const response = await api.delete(`/cart/items/${productId}`);
    return response.data?.data;
  },

  async clearCart() {
    const response = await api.delete('/cart');
    return response.data?.data;
  },

  async moveToWishlist(productId) {
    const response = await api.post(`/cart/items/${productId}/move-to-wishlist`);
    return response.data?.data;
  },

  async moveWishlistToCart(productId, quantity) {
    const response = await api.post(`/cart/from-wishlist/${productId}`, null, {
      params: quantity ? { quantity } : {},
    });
    return response.data?.data;
  },

  async syncPreview(items) {
    const response = await api.post('/cart/sync-preview', { items });
    return response.data?.data;
  },
};
