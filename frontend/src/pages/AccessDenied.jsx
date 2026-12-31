import { ArrowLeft, Home, ShieldAlert } from 'lucide-react';
import Button from '../components/common/Button';
import { useAuth } from '../hooks/useAuth';
import { ROUTES } from '../constants/routes';

export default function AccessDenied() {
  const { isAuthenticated, getDefaultDashboardPath } = useAuth();
  const dashboardPath = isAuthenticated ? getDefaultDashboardPath() : ROUTES.HOME;

  return (
    <div className="mx-auto flex max-w-xl flex-col items-center px-4 py-20 text-center">
      <span className="flex h-16 w-16 items-center justify-center rounded-2xl bg-red-50 text-danger">
        <ShieldAlert className="h-8 w-8" aria-hidden="true" />
      </span>
      <p className="mt-4 text-xs font-bold uppercase tracking-widest text-danger">HTTP 403</p>
      <h1 className="mt-2 font-display text-3xl font-bold text-dark">Access Denied</h1>
      <p className="mt-3 text-sm leading-relaxed text-muted">
        You do not have permission to access this page. Please verify your active role for this tab
        or return to your authorized dashboard.
      </p>

      <div className="mt-8 flex flex-wrap justify-center gap-3">
        {isAuthenticated ? (
          <Button to={dashboardPath} variant="primary">
            <ArrowLeft className="h-4 w-4" aria-hidden="true" />
            Go to Dashboard
          </Button>
        ) : (
          <Button to={ROUTES.LOGIN} variant="primary">
            Sign In
          </Button>
        )}
        <Button to={ROUTES.HOME} variant="outline">
          <Home className="h-4 w-4" aria-hidden="true" />
          Return to Home
        </Button>
      </div>
    </div>
  );
}
