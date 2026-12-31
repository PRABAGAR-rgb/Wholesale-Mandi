import api from './api';

export async function getCategories(signal) {
  const response = await api.get('/categories', { signal });
  return response.data?.data || [];
}

export async function getCategoryBySlug(slug, signal) {
  const response = await api.get(`/categories/${encodeURIComponent(slug)}`, { signal });
  return response.data?.data;
}

export async function getAdminCategories() {
  const response = await api.get('/admin/categories');
  return response.data?.data || [];
}

export async function createAdminCategory(payload) {
  const response = await api.post('/admin/categories', payload);
  return response.data?.data;
}

export async function updateAdminCategory(id, payload) {
  const response = await api.put(`/admin/categories/${id}`, payload);
  return response.data?.data;
}

export async function updateAdminCategoryStatus(id, active) {
  const response = await api.patch(`/admin/categories/${id}/status`, null, {
    params: { active },
  });
  return response.data?.data;
}

export async function deleteAdminCategory(id) {
  const response = await api.delete(`/admin/categories/${id}`);
  return response.data;
}
