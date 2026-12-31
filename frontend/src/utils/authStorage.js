import { clearTabSessionId, getTabId, getTabSessionId, setTabSessionId } from './tabSession';

// Access token lives strictly in React/JS memory of the current browser tab
let inMemoryAccessToken = null;

export function setAccessToken(token) {
  inMemoryAccessToken = token || null;
}

export function getAccessToken() {
  return inMemoryAccessToken;
}

export function bindTabAuthenticationSession(accessToken, sessionId) {
  setAccessToken(accessToken);
  if (sessionId) {
    setTabSessionId(sessionId);
  }
}

export function clearTabAuthenticationState() {
  inMemoryAccessToken = null;
  clearTabSessionId();
}

export function getTabAuthHeaders() {
  const headers = {
    'X-Tab-Instance-Id': getTabId(),
  };
  const sessionId = getTabSessionId();
  if (sessionId) {
    headers['X-Auth-Session-Id'] = sessionId;
  }
  return headers;
}

/**
 * Removes any legacy shared auth keys from localStorage without wiping public preferences.
 */
export function purgeLegacySharedAuthKeys() {
  try {
    if (typeof window === 'undefined' || !window.localStorage) return;
    const legacyKeys = ['token', 'accessToken', 'refreshToken', 'user', 'roles', 'auth_user'];
    for (const key of legacyKeys) {
      window.localStorage.removeItem(key);
    }
  } catch {
    // ignore
  }
}
