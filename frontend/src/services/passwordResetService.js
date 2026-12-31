import api from './api';

export const passwordResetService = {
  async requestResetOtp(email) {
    const response = await api.post('/auth/forgot-password', { email });
    return response.data;
  },

  async verifyResetOtp({ email, otp }) {
    const response = await api.post('/auth/verify-reset-otp', { email, otp });
    return response.data;
  },

  async resetPassword({ resetToken, token, newPassword, confirmPassword }) {
    const response = await api.post('/auth/reset-password', {
      resetToken,
      token,
      newPassword,
      confirmPassword,
    });
    return response.data;
  },

  async validateInvitation(token, signal) {
    const response = await api.get('/auth/invitation/validate', {
      params: { token },
      signal,
    });
    return response.data;
  },

  async acceptInvitation({ token, newPassword, confirmPassword }) {
    const response = await api.post('/auth/invitation/accept', {
      token,
      newPassword,
      confirmPassword,
    });
    return response.data;
  },
};
