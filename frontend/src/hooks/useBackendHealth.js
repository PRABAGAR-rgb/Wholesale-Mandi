import { useCallback, useEffect, useState } from 'react';
import { checkBackendHealth } from '../services/healthService';

/**
 * Development hook that queries GET /api/v1/health and tracks live backend & database status.
 */
export function useBackendHealth(enabled = import.meta.env.DEV) {
  const [state, setState] = useState({
    loading: enabled,
    backendReachable: false,
    databaseConnected: false,
    statusText: enabled ? 'Checking connection' : '',
    message: '',
    data: null,
  });

  const refresh = useCallback(async () => {
    if (!enabled) return;
    setState((prev) => ({
      ...prev,
      loading: true,
      statusText: 'Checking connection',
    }));

    const result = await checkBackendHealth();
    setState({
      loading: false,
      backendReachable: result.backendReachable,
      databaseConnected: result.databaseConnected,
      statusText: result.statusText,
      message: result.message,
      data: result.data,
    });
  }, [enabled]);

  useEffect(() => {
    if (enabled) {
      refresh();
    }
  }, [enabled, refresh]);

  return { ...state, refresh };
}
