import api from './api';

export const documentService = {
  async uploadDocument(
    { documentType, documentSide = 'SINGLE', documentNumber, documentHolderName, issueDate, expiryDate, file },
    onUploadProgress
  ) {
    const formData = new FormData();
    formData.append('documentType', documentType);
    formData.append('documentSide', documentSide);
    if (documentNumber) formData.append('documentNumber', documentNumber);
    if (documentHolderName) formData.append('documentHolderName', documentHolderName);
    if (issueDate) formData.append('issueDate', issueDate);
    if (expiryDate) formData.append('expiryDate', expiryDate);
    formData.append('file', file);

    const response = await api.post('/delivery-partner/kyc/documents', formData, {
      headers: { 'Content-Type': 'multipart/form-data' },
      onUploadProgress,
    });
    return response.data?.data;
  },

  async replaceDocument(
    documentId,
    { documentNumber, documentHolderName, issueDate, expiryDate, file },
    onUploadProgress
  ) {
    const formData = new FormData();
    if (documentNumber) formData.append('documentNumber', documentNumber);
    if (documentHolderName) formData.append('documentHolderName', documentHolderName);
    if (issueDate) formData.append('issueDate', issueDate);
    if (expiryDate) formData.append('expiryDate', expiryDate);
    formData.append('file', file);

    const response = await api.put(`/delivery-partner/kyc/documents/${documentId}`, formData, {
      headers: { 'Content-Type': 'multipart/form-data' },
      onUploadProgress,
    });
    return response.data?.data;
  },

  async deleteDocument(documentId) {
    const response = await api.delete(`/delivery-partner/kyc/documents/${documentId}`);
    return response.data;
  },

  async fetchOwnDocumentPreviewBlob(documentId) {
    const response = await api.get(`/delivery-partner/kyc/documents/${documentId}/preview`, {
      responseType: 'blob',
    });
    return {
      blob: response.data,
      contentType: response.headers['content-type'] || response.data?.type || 'application/octet-stream',
    };
  },

  async fetchAdminDocumentPreviewBlob(documentId) {
    const response = await api.get(`/admin/kyc/documents/${documentId}/preview`, {
      responseType: 'blob',
    });
    return {
      blob: response.data,
      contentType: response.headers['content-type'] || response.data?.type || 'application/octet-stream',
    };
  },

  async fetchAuthenticatedPhotoBlob(photoUrl) {
    if (!photoUrl) return null;
    const normalizedPath = photoUrl.startsWith('/api/v1')
      ? photoUrl.replace(/^\/api\/v1/, '')
      : photoUrl;
    const response = await api.get(normalizedPath, { responseType: 'blob' });
    return response.data;
  },
};
