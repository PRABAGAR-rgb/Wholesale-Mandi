import api from './api';

export const analyticsService = {
  getExecutiveOverview: (params) => api.get('/admin/analytics/overview', { params }).then((r) => r.data.data),
  getSalesAnalytics: (params) => api.get('/admin/analytics/sales', { params }).then((r) => r.data.data),
  getProductAnalytics: (params) => api.get('/admin/analytics/products', { params }).then((r) => r.data.data),
  getInventoryAnalytics: () => api.get('/admin/analytics/inventory').then((r) => r.data.data),
  getWastageAnalytics: (params) => api.get('/admin/analytics/wastage', { params }).then((r) => r.data.data),
  getCustomerAnalytics: (refreshSegments = false) =>
    api.get('/admin/analytics/customers', { params: { refreshSegments } }).then((r) => r.data.data),
  getSupplierAnalytics: (params) => api.get('/admin/analytics/suppliers', { params }).then((r) => r.data.data),
  getFinancialAnalytics: (params) => api.get('/admin/analytics/financials', { params }).then((r) => r.data.data),
  getPaymentAnalytics: (params) => api.get('/admin/analytics/payments', { params }).then((r) => r.data.data),
  getDeliveryAnalytics: (params) => api.get('/admin/analytics/deliveries', { params }).then((r) => r.data.data),
  getAnalyticsJobs: () => api.get('/admin/analytics/jobs').then((r) => r.data.data),
  triggerAggregationJob: () => api.post('/admin/analytics/jobs/aggregate').then((r) => r.data.data),

  getCustomerSelfAnalytics: () => api.get('/customer/analytics/my-purchases').then((r) => r.data.data),
  getCustomerRecommendations: (limit = 8) =>
    api.get('/customer/recommendations', { params: { limit } }).then((r) => r.data.data),
  getSupplierSelfPerformance: () => api.get('/supplier/analytics/my-performance').then((r) => r.data.data),
  getDeliverySelfPerformance: () => api.get('/delivery-partner/analytics/my-performance').then((r) => r.data.data),
};
