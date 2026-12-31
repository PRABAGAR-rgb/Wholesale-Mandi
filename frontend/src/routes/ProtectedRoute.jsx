import { Navigate, Outlet, useLocation } from 'react-router-dom';
import { useAuth } from '../hooks/useAuth';
import { ROUTES } from '../constants/routes';
import LoadingSpinner from '../components/common/LoadingSpinner';
import { sanitizeRedirectPath } from '../utils/validation';

/**
 * Requires an authenticated session and enforces mandatory password change before protected routes.
 */
export default function ProtectedRoute({ allowPasswordChange = false, children }) {
  const { isAuthenticated, isLoading, user } = useAuth();
  const location = useLocation();

  if (isLoading) {
    return (
      <div className="flex min-h-[60vh] items-center justify-center">
        <LoadingSpinner label="Verifying session..." />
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

  if (user?.passwordChangeRequired && !allowPasswordChange) {
    return <Navigate to={ROUTES.CHANGE_PASSWORD} replace />;
  }

  return children || <Outlet />;
}
