import api from './api';

export const profileService = {
  async getProfile() {
    const response = await api.get('/profile');
    return response.data;
  },

  async updateProfile(payload) {
    const response = await api.patch('/profile', payload);
    return response.data;
  },

  async getBusinessProfile() {
    const response = await api.get('/profile/business');
    return response.data;
  },

  async updateBusinessProfile(payload) {
    const response = await api.patch('/profile/business', payload);
    return response.data;
  },

  async getPhotoMetadata() {
    const response = await api.get('/profile/photo');
    return response.data;
  },

  async uploadPhoto(file, onUploadProgress) {
    const formData = new FormData();
    formData.append('file', file);
    const response = await api.post('/profile/photo', formData, {
      headers: { 'Content-Type': 'multipart/form-data' },
      onUploadProgress,
    });
    return response.data;
  },

  async removePhoto() {
    const response = await api.delete('/profile/photo');
    return response.data;
  },
};
