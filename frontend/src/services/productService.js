import api from './api';

export async function getProducts(params = {}, signal) {
  const cleanParams = Object.fromEntries(
    Object.entries(params).filter(([, value]) => value !== '' && value !== null && value !== undefined)
  );
  const response = await api.get('/products', { params: cleanParams, signal });
  return response.data?.data;
}

export async function getFeaturedProducts(limit = 8, signal) {
  const response = await api.get('/products/featured', { params: { limit }, signal });
  return response.data?.data || [];
}

export async function getProductBySlug(slug, signal) {
  const response = await api.get(`/products/${encodeURIComponent(slug)}`, { signal });
  return response.data?.data;
}

export async function getRelatedProducts(slug, limit = 4, signal) {
  const response = await api.get(`/products/${encodeURIComponent(slug)}/related`, {
    params: { limit },
    signal,
  });
  return response.data?.data || [];
}

export async function getBulkPricing(slug, signal) {
  const response = await api.get(`/products/${encodeURIComponent(slug)}/bulk-pricing`, { signal });
  return response.data?.data || [];
}

export async function getSearchSuggestions(query, limit = 6, signal) {
  const response = await api.get('/search/suggestions', {
    params: { q: query, limit },
    signal,
  });
  return response.data?.data || { query, products: [], categories: [] };
}

export async function previewWholesalePrice(productId, { quantity, unit }, signal) {
  const response = await api.post(
    `/products/${productId}/price-preview`,
    { quantity, unit },
    { signal }
  );
  return response.data?.data;
}
