import { Navigate, Outlet, useLocation } from 'react-router-dom';
import { useAuth } from '../hooks/useAuth';
import { ROUTES } from '../constants/routes';
import LoadingSpinner from '../components/common/LoadingSpinner';
import { sanitizeRedirectPath } from '../utils/validation';

/**
 * Guards routes by required backend-assigned roles in the current browser tab.
 */
export default function RoleRoute({ allowedRoles = [], children }) {
  const { isAuthenticated, isLoading, hasAnyRole, user } = useAuth();
  const location = useLocation();

  if (isLoading) {
    return (
      <div className="flex min-h-[60vh] items-center justify-center">
        <LoadingSpinner label="Checking permissions..." />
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

  if (allowedRoles.length > 0 && !hasAnyRole(allowedRoles)) {
    return <Navigate to={ROUTES.UNAUTHORIZED} replace />;
  }

  return children || <Outlet />;
}
