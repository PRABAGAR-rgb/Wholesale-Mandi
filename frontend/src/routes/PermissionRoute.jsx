import { Navigate, Outlet, useLocation } from 'react-router-dom';
import { useAuth } from '../hooks/useAuth';
import { ROUTES } from '../constants/routes';
import LoadingSpinner from '../components/common/LoadingSpinner';
import { sanitizeRedirectPath } from '../utils/validation';

/**
 * Guards routes by granular backend-resolved permissions in the current browser tab.
 */
export default function PermissionRoute({ requiredPermissions = [], requireAll = false, children }) {
  const { isAuthenticated, isLoading, hasPermission, hasAnyPermission, user } = useAuth();
  const location = useLocation();

  if (isLoading) {
    return (
      <div className="flex min-h-[60vh] items-center justify-center">
        <LoadingSpinner label="Verifying permissions..." />
      </div>
    );
  }

  if (!isAuthenticated) {
    const safeRedirect = sanitizeRedirectPath(
      `${location.pathname}${location.search}`,
      ROUTES.HOME
    );
    return (
      <Navigate
        to={`${ROUTES.LOGIN}?redirect=${encodeURIComponent(safeRedirect)}`}
        replace
      />
    );
  }

  if (user?.passwordChangeRequired) {
    return <Navigate to={ROUTES.CHANGE_PASSWORD} replace />;
  }

  if (requiredPermissions.length > 0) {
    const allowed = requireAll
      ? requiredPermissions.every((perm) => hasPermission(perm))
      : hasAnyPermission(requiredPermissions);
    if (!allowed) {
      return <Navigate to={ROUTES.UNAUTHORIZED} replace />;
    }
  }

  return children || <Outlet />;
}
