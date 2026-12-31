import axios from 'axios';
import {
  clearTabAuthenticationState,
  getAccessToken,
  getTabAuthHeaders,
  setAccessToken,
} from '../utils/authStorage';
import { getTabId, getTabSessionId, setTabSessionId } from '../utils/tabSession';

const API_BASE_URL =
  import.meta.env.VITE_API_BASE_URL?.trim() || 'http://localhost:8080/api/v1';

let inMemoryCsrfToken = null;
let onSessionExpiredCallback = null;
let inflightRefreshPromise = null;

export { getAccessToken, setAccessToken };

export function setSessionExpiredHandler(handler) {
  onSessionExpiredCallback = handler;
}

const COOKIE_CSRF_PATHS = ['/auth/refresh', '/auth/logout', '/auth/logout-all'];

const api = axios.create({
  baseURL: API_BASE_URL,
  timeout: 10000,
  withCredentials: true,
  headers: {
    'Content-Type': 'application/json',
    Accept: 'application/json',
  },
});

async function ensureCsrfToken() {
  if (inMemoryCsrfToken) {
    return inMemoryCsrfToken;
  }
  const response = await axios.get(`${API_BASE_URL}/auth/csrf`, {
    withCredentials: true,
  });
  inMemoryCsrfToken = response?.data?.data?.token || null;
  return inMemoryCsrfToken;
}

export async function refreshCsrfToken() {
  inMemoryCsrfToken = null;
  return ensureCsrfToken();
}

export async function refreshTabSession() {
  const activeSessionId = getTabSessionId();
  if (!activeSessionId) {
    throw new Error('No tab authentication session to restore');
  }
  if (!inflightRefreshPromise) {
    inflightRefreshPromise = (async () => {
      const csrfToken = await refreshCsrfToken();
      const refreshRes = await axios.post(
        `${API_BASE_URL}/auth/refresh`,
        {},
        {
          withCredentials: true,
          headers: {
            'X-Auth-Session-Id': activeSessionId,
            'X-Tab-Instance-Id': getTabId(),
            ...(csrfToken ? { 'X-XSRF-TOKEN': csrfToken } : {}),
          },
        }
      );
      const payload = refreshRes?.data?.data;
      const newToken = payload?.accessToken || null;
      const returnedSessionId = payload?.sessionId || activeSessionId;
      if (getTabSessionId() === activeSessionId) {
        setAccessToken(newToken);
        setTabSessionId(returnedSessionId);
      }
      return refreshRes.data;
    })().finally(() => {
      inflightRefreshPromise = null;
    });
  }
  return inflightRefreshPromise;
}

api.interceptors.request.use(
  async (config) => {
    config.headers = config.headers || {};

    const accessToken = getAccessToken();
    if (accessToken) {
      config.headers.Authorization = `Bearer ${accessToken}`;
    }

    const tabHeaders = getTabAuthHeaders();
    Object.assign(config.headers, tabHeaders);
    config._tabSessionSnapshot = tabHeaders['X-Auth-Session-Id'] || null;

    const url = config.url || '';
    const isCookieCsrfEndpoint = COOKIE_CSRF_PATHS.some((path) => url.includes(path));
    if (isCookieCsrfEndpoint) {
      try {
        const csrfToken = await ensureCsrfToken();
        if (csrfToken) {
          config.headers['X-XSRF-TOKEN'] = csrfToken;
        }
      } catch {
        // Server enforces CSRF if missing
      }
    }

    return config;
  },
  (error) => Promise.reject(error)
);

function normalizeApiError(error) {
  if (axios.isCancel(error) || error.code === 'ERR_CANCELED') {
    return {
      isCanceled: true,
      isNetworkError: false,
      errorType: 'CANCELED',
      status: null,
      message: 'Request was canceled.',
      fieldErrors: null,
      data: null,
    };
  }

  if (!error.response) {
    const currentOrigin = typeof window !== 'undefined' ? window.location.origin : 'this origin';
    if (error.code === 'ECONNABORTED') {
      return {
        isNetworkError: true,
        errorType: 'TIMEOUT',
        status: null,
        message: `Request timed out while waiting for the FreshBulk backend server (${API_BASE_URL}).`,
        fieldErrors: null,
        data: null,
      };
    }

    return {
      isNetworkError: true,
      errorType: 'NETWORK_OR_CORS',
      status: null,
      message: `Unable to reach the FreshBulk backend server (${API_BASE_URL}). Verify the Spring Boot backend is running on port 8080 and CORS allows ${currentOrigin}.`,
      fieldErrors: null,
      data: null,
    };
  }

  const { status, data } = error.response;
  const payloadData = data?.data || null;
  const code = data?.code || payloadData?.errorCode || null;
  let errorType = 'SERVER';
  let fieldErrors = null;
  let message = data?.message || `Request failed with status ${status}`;

  if (status === 400) {
    errorType = 'VALIDATION';
    if (payloadData && typeof payloadData === 'object' && !Array.isArray(payloadData)) {
      fieldErrors = payloadData;
      const details = Object.entries(payloadData)
        .map(([field, msg]) => `${field}: ${msg}`)
        .join('; ');
      if (details) {
        message = `${message} (${details})`;
      }
    }
  } else if (status === 401) {
    errorType = 'UNAUTHORIZED';
  } else if (status === 403) {
    errorType = 'FORBIDDEN';
  } else if (status === 404) {
    errorType = 'NOT_FOUND';
  } else if (status === 409) {
    errorType = 'CONFLICT';
  } else if (status === 429) {
    errorType = 'RATE_LIMIT';
  } else if (status >= 500) {
    errorType = 'SERVER';
    if (status === 503 && !data?.message) {
      message = 'FreshBulk database or backend service is temporarily unavailable.';
    }
  }

  return {
    isNetworkError: false,
    errorType,
    status,
    code,
    message,
    fieldErrors,
    data: payloadData,
    raw: data,
  };
}

api.interceptors.response.use(
  (response) => response,
  async (error) => {
    const originalRequest = error.config || {};
    const status = error.response?.status;
    const url = originalRequest.url || '';

    const isAuthAttempt =
      url.includes('/auth/login') ||
      url.includes('/auth/refresh') ||
      url.includes('/auth/register') ||
      url.includes('/auth/csrf');

    const activeSessionId = getTabSessionId();
    const requestSessionId = originalRequest._tabSessionSnapshot || activeSessionId;

    // Only attempt tab-scoped refresh on 401 (never on 403 Forbidden) when this tab holds an active session
    if (
      status === 401 &&
      !originalRequest._retry &&
      !isAuthAttempt &&
      activeSessionId &&
      requestSessionId === activeSessionId
    ) {
      originalRequest._retry = true;
      try {
        await refreshTabSession();
        const freshToken = getAccessToken();
        if (freshToken && getTabSessionId() === activeSessionId) {
          originalRequest.headers = originalRequest.headers || {};
          originalRequest.headers.Authorization = `Bearer ${freshToken}`;
          originalRequest.headers['X-Auth-Session-Id'] = getTabSessionId();
          originalRequest.headers['X-Tab-Instance-Id'] = getTabId();
          return api(originalRequest);
        }
      } catch (refreshError) {
        if (getTabSessionId() === activeSessionId) {
          clearTabAuthenticationState();
          inMemoryCsrfToken = null;
          if (onSessionExpiredCallback) {
            onSessionExpiredCallback();
          }
        }
        return Promise.reject(normalizeApiError(refreshError));
      }
    }

    return Promise.reject(normalizeApiError(error));
  }
);

export { API_BASE_URL };
export default api;
