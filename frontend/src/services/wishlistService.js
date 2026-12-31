import api from './api';

export async function getWishlist(page = 0, size = 50, signal) {
  const response = await api.get('/wishlist', { params: { page, size }, signal });
  return response.data?.data;
}

export async function addWishlistItem(productId) {
  const response = await api.post('/wishlist/items', { productId });
  return response.data?.data;
}

export async function removeWishlistItem(productId) {
  const response = await api.delete(`/wishlist/items/${productId}`);
  return response.data;
}

export async function getWishlistCount(signal) {
  const response = await api.get('/wishlist/count', { signal });
  return response.data?.data?.count ?? 0;
}
