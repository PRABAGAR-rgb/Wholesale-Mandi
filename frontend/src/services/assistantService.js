import api from './api';

export const assistantService = {
  query: (payload) => api.post('/admin/assistant/query', payload).then((r) => r.data.data),
  getSuggestions: () => api.get('/admin/assistant/suggestions').then((r) => r.data.data),
};
