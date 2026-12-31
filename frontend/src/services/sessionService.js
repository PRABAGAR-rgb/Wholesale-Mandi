import api from './api';

export const sessionService = {
  async getSessions(signal) {
    const response = await api.get('/sessions', { signal });
    return response.data;
  },

  async revokeSession(sessionId) {
    const response = await api.delete(`/sessions/${encodeURIComponent(sessionId)}`);
    return response.data;
  },

  async adminRevokeSession(sessionId) {
    const response = await api.delete(`/super-admin/sessions/${encodeURIComponent(sessionId)}`);
    return response.data;
  },
};
