import { useCallback, useEffect, useMemo, useState } from 'react';
import { AuthContext } from './authContextObject';
import { authService } from '../services/authService';
import { setSessionExpiredHandler } from '../services/api';
import {
  bindTabAuthenticationSession,
  clearTabAuthenticationState,
  purgeLegacySharedAuthKeys,
} from '../utils/authStorage';
import { initializeTabSession } from '../utils/tabSession';
import { getDefaultDashboardForRoles } from '../utils/roleRedirect';

let inflightRestorePromise = null;

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [accessToken, setTokenState] = useState(null);
  const [sessionId, setSessionId] = useState(null);
  const [tabId, setTabId] = useState(null);
  const [isLoading, setIsLoading] = useState(true);
  const [pendingApprovalInfo, setPendingApprovalInfo] = useState(null);

  const clearAuth = useCallback(() => {
    clearTabAuthenticationState();
    setTokenState(null);
    setSessionId(null);
    setUser(null);
  }, []);

  const applySessionPayload = useCallback((loginData) => {
    const token = loginData?.accessToken || null;
    const sid = loginData?.sessionId || null;
    const authUser = loginData?.user || null;
    bindTabAuthenticationSession(token, sid);
    setTokenState(token);
    setSessionId(sid);
    setUser(authUser);
    setPendingApprovalInfo(null);
    return authUser;
  }, []);

  const refreshSession = useCallback(async () => {
    try {
      const response = await authService.refresh();
      return applySessionPayload(response?.data);
    } catch {
      clearAuth();
      return null;
    }
  }, [applySessionPayload, clearAuth]);

  const restoreSession = useCallback(async () => {
    if (!inflightRestorePromise) {
      inflightRestorePromise = (async () => {
        purgeLegacySharedAuthKeys();
        const { tabId: initializedTabId, sessionId: restoredSid } = await initializeTabSession();

        // Only restore if this exact tab possesses a non-duplicated tab-scoped sessionId in sessionStorage
        if (!restoredSid) {
          return { initializedTabId, restoredData: null, user: null };
        }

        const response = await authService.refresh();
        const restoredData = response?.data || null;
        let currentUser = restoredData?.user || null;
        try {
          const meRes = await authService.getMe();
          if (meRes?.data?.user) {
            currentUser = meRes.data.user;
          }
        } catch {
          // Login/refresh payload already includes authoritative roles & permissions
        }
        return { initializedTabId, restoredData, user: currentUser };
      })().finally(() => {
        inflightRestorePromise = null;
      });
    }

    try {
      const result = await inflightRestorePromise;
      setTabId(result.initializedTabId);
      if (!result.restoredData) {
        clearAuth();
        return null;
      }
      applySessionPayload({ ...result.restoredData, user: result.user });
      return result.user;
    } catch {
      clearAuth();
      return null;
    }
  }, [applySessionPayload, clearAuth]);

  useEffect(() => {
    setSessionExpiredHandler(() => {
      clearAuth();
    });

    let mounted = true;
    (async () => {
      await restoreSession();
      if (mounted) {
        setIsLoading(false);
      }
    })();

    return () => {
      mounted = false;
    };
  }, [clearAuth, restoreSession]);

  const login = useCallback(
    async (credentials) => {
      try {
        const response = await authService.login(credentials);
        const loggedInUser = applySessionPayload(response?.data);
        return {
          success: true,
          user: loggedInUser,
          sessionId: response?.data?.sessionId || null,
          defaultDashboard: getDefaultDashboardForRoles(loggedInUser?.roles || []),
        };
      } catch (error) {
        const errorCode = error?.code || error?.data?.errorCode;
        if (
          error?.status === 403 &&
          (errorCode === 'ACCOUNT_PENDING_APPROVAL' ||
            errorCode === 'ACCOUNT_REJECTED' ||
            errorCode === 'EMAIL_NOT_VERIFIED')
        ) {
          setPendingApprovalInfo({
            email: credentials.email,
            errorCode,
            message: error.message,
            ...(error.data || {}),
          });
        }
        throw error;
      }
    },
    [applySessionPayload]
  );

  const logout = useCallback(async () => {
    try {
      await authService.logout();
    } catch {
      // Clear current tab local state even if backend session was already revoked/expired
    } finally {
      clearAuth();
      setPendingApprovalInfo(null);
    }
  }, [clearAuth]);

  const logoutAll = useCallback(async () => {
    try {
      await authService.logoutAll();
    } finally {
      clearAuth();
      setPendingApprovalInfo(null);
    }
  }, [clearAuth]);

  const getCurrentUser = useCallback(async () => {
    const response = await authService.getMe();
    if (response?.data?.user) {
      setUser(response.data.user);
      return response.data.user;
    }
    return null;
  }, []);

  const updateProfile = useCallback((updatedFields) => {
    setUser((prev) => (prev ? { ...prev, ...updatedFields } : prev));
  }, []);

  const roles = useMemo(() => user?.roles || [], [user]);
  const permissions = useMemo(() => user?.permissions || [], [user]);

  const hasRole = useCallback((role) => roles.includes(role), [roles]);

  const hasAnyRole = useCallback(
    (allowedRoles = []) => allowedRoles.some((role) => roles.includes(role)),
    [roles]
  );

  const hasPermission = useCallback(
    (permission) => permissions.includes(permission),
    [permissions]
  );

  const hasAnyPermission = useCallback(
    (requiredPermissions = []) =>
      requiredPermissions.some((permission) => permissions.includes(permission)),
    [permissions]
  );

  const value = useMemo(
    () => ({
      user,
      roles,
      permissions,
      sessionId,
      tabId,
      accessToken,
      isAuthenticated: Boolean(user && accessToken && sessionId),
      isLoading,
      pendingApprovalInfo,
      setPendingApprovalInfo,
      login,
      logout,
      logoutAll,
      restoreSession,
      refreshSession,
      getCurrentUser,
      updateProfile,
      hasRole,
      hasAnyRole,
      hasPermission,
      hasAnyPermission,
      getDefaultDashboardPath: () => getDefaultDashboardForRoles(roles),
    }),
    [
      user,
      roles,
      permissions,
      sessionId,
      tabId,
      accessToken,
      isLoading,
      pendingApprovalInfo,
      login,
      logout,
      logoutAll,
      restoreSession,
      refreshSession,
      getCurrentUser,
      updateProfile,
      hasRole,
      hasAnyRole,
      hasPermission,
      hasAnyPermission,
    ]
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}
