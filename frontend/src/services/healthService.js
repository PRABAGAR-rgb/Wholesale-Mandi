import api from './api';

/**
 * Calls GET /api/v1/health on the Spring Boot backend and returns normalized status details.
 * Never fabricates a healthy response if the backend or MySQL database is unreachable.
 */
export async function checkBackendHealth() {
  try {
    const response = await api.get('/health');
    const payload = response.data;
    const healthData = payload?.data;
    const dbConnected = healthData?.database === 'CONNECTED';

    return {
      backendReachable: true,
      databaseConnected: dbConnected,
      statusText: dbConnected ? 'Database connected' : 'Backend connected',
      message: payload?.message || 'FreshBulk backend is operational',
      data: healthData,
      timestamp: payload?.timestamp || null,
    };
  } catch (error) {
    // HTTP 503 means backend responded, but MySQL database is unavailable
    if (error && !error.isNetworkError && error.status === 503) {
      return {
        backendReachable: true,
        databaseConnected: false,
        statusText: 'Backend connected (DB disconnected)',
        message: error.message || 'Database connection unavailable',
        data: error.data,
        timestamp: error.raw?.timestamp || null,
      };
    }

    return {
      backendReachable: false,
      databaseConnected: false,
      statusText: 'Backend unavailable',
      message: error?.message || 'Backend service is unavailable',
      data: null,
      timestamp: null,
    };
  }
}
