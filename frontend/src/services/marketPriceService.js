import api from './api';

export async function getTodayPrices(params = {}, signal) {
  const cleanParams = Object.fromEntries(
    Object.entries(params).filter(([, value]) => value !== '' && value !== null && value !== undefined)
  );
  const response = await api.get('/prices/today', { params: cleanParams, signal });
  return response.data?.data || [];
}

export async function getProductPriceHistory(slug, days, signal) {
  const params = days ? { days } : {};
  const response = await api.get(`/products/${encodeURIComponent(slug)}/price-history`, {
    params,
    signal,
  });
  return response.data?.data || [];
}
