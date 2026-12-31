import { Navigate, Outlet } from 'react-router-dom';
import { useAuth } from '../hooks/useAuth';
import { ROUTES } from '../constants/routes';
import LoadingSpinner from '../components/common/LoadingSpinner';

/**
 * Prevents authenticated users from accessing guest-only login/registration screens.
 */
export default function GuestRoute({ children }) {
  const { isAuthenticated, isLoading, user, getDefaultDashboardPath } = useAuth();

  if (isLoading) {
    return (
      <div className="flex min-h-[60vh] items-center justify-center">
        <LoadingSpinner label="Checking session..." />
      </div>
    );
  }

  if (isAuthenticated) {
    if (user?.passwordChangeRequired) {
      return <Navigate to={ROUTES.CHANGE_PASSWORD} replace />;
    }
    return <Navigate to={getDefaultDashboardPath()} replace />;
  }

  return children || <Outlet />;
}
