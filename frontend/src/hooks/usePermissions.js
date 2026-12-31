import { useAuth } from './useAuth';

export function usePermissions() {
  const { roles, permissions, hasRole, hasAnyRole, hasPermission, hasAnyPermission } = useAuth();
  return {
    roles,
    permissions,
    hasRole,
    hasAnyRole,
    hasPermission,
    hasAnyPermission,
  };
}
