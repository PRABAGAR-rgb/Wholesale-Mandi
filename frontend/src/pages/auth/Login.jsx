import { useState } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import { ArrowLeft, Loader2, LogIn } from 'lucide-react';
import AuthLayout from '../../components/auth/AuthLayout';
import AuthError from '../../components/auth/AuthError';
import PasswordInput from '../../components/auth/PasswordInput';
import Modal from '../../components/common/Modal';
import { useAuth } from '../../hooks/useAuth';
import { ROUTES } from '../../constants/routes';
import { isValidEmail } from '../../utils/validation';
import { getAvailableRoleDashboards, resolvePostLoginDestination } from '../../utils/roleRedirect';

export default function Login() {
  const [searchParams] = useSearchParams();
  const navigate = useNavigate();
  const { login } = useAuth();

  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [fieldErrors, setFieldErrors] = useState({});
  const [serverError, setServerError] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [multiRoleChoices, setMultiRoleChoices] = useState(null);

  const rawRedirect = searchParams.get('redirect');

  const validate = () => {
    const errors = {};
    if (!isValidEmail(email)) {
      errors.email = 'Please enter a valid email address.';
    }
    if (!password) {
      errors.password = 'Password is required.';
    }
    setFieldErrors(errors);
    return Object.keys(errors).length === 0;
  };

  const handleSubmit = async (event) => {
    event.preventDefault();
    if (submitting) return;
    setServerError('');

    if (!validate()) return;

    setSubmitting(true);
    try {
      const result = await login({ email: email.trim(), password });
      if (result.user?.passwordChangeRequired) {
        navigate(ROUTES.CHANGE_PASSWORD, { replace: true });
        return;
      }
      const userRoles = result.user?.roles || [];
      if (userRoles.length > 1 && !rawRedirect) {
        setMultiRoleChoices(getAvailableRoleDashboards(userRoles));
        return;
      }
      const target = resolvePostLoginDestination(rawRedirect, userRoles);
      navigate(target, { replace: true });
    } catch (error) {
      const errorCode = error?.code || error?.data?.errorCode;
      if (error?.status === 403 && errorCode === 'EMAIL_NOT_VERIFIED') {
        navigate(`${ROUTES.VERIFY_EMAIL}?email=${encodeURIComponent(email.trim())}`, {
          replace: true,
          state: {
            fromLogin: true,
            email: email.trim(),
            message: error?.message,
          },
        });
        return;
      }
      if (
        error?.status === 403 &&
        (errorCode === 'ACCOUNT_PENDING_APPROVAL' || errorCode === 'ACCOUNT_REJECTED')
      ) {
        navigate(ROUTES.PENDING_APPROVAL, { replace: true });
        return;
      }
      setServerError(error?.message || 'Unable to sign in. Please verify your credentials.');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <AuthLayout showSplitHero>
      <Modal
        isOpen={Boolean(multiRoleChoices)}
        onClose={() => {
          if (multiRoleChoices?.[0]) {
            navigate(multiRoleChoices[0].path, { replace: true });
          }
        }}
        title="Choose Active Workspace for This Tab"
      >
        <p className="text-sm text-muted">
          Your account holds multiple backend-assigned roles. Choose which workspace to open in this browser tab:
        </p>
        <div className="mt-4 space-y-2.5">
          {(multiRoleChoices || []).map((choice) => (
            <button
              key={choice.role}
              type="button"
              onClick={() => navigate(choice.path, { replace: true })}
              className="flex w-full items-center justify-between rounded-xl border border-emerald-200 bg-mint-bg/60 px-4 py-3 text-left text-sm font-semibold text-primary-dark transition hover:bg-mint-bg cursor-pointer"
            >
              <span>{choice.label}</span>
              <span className="text-xs font-medium text-primary">{choice.role}</span>
            </button>
          ))}
        </div>
      </Modal>
      <div className="mx-auto w-full max-w-md rounded-2xl border border-gray-100 bg-white p-6 shadow-sm sm:p-8">
        <div className="hidden items-center justify-between lg:flex">
          <Link
            to={ROUTES.HOME}
            className="inline-flex items-center gap-1.5 text-xs font-semibold text-primary hover:underline"
          >
            <ArrowLeft className="h-3.5 w-3.5" aria-hidden="true" />
            Back to Home
          </Link>
        </div>

        <div className="mt-2 lg:mt-4">
          <h2 className="font-display text-2xl font-bold text-dark">Welcome Back</h2>
          <p className="mt-1 text-sm text-muted">
            Sign in to access your FreshBulk wholesale account.
          </p>
        </div>

        <form onSubmit={handleSubmit} noValidate className="mt-6 space-y-4">
          <AuthError message={serverError} />

          <div>
            <label htmlFor="login-email" className="block text-xs font-semibold text-dark sm:text-sm">
              Email Address
            </label>
            <input
              id="login-email"
              name="email"
              type="email"
              autoComplete="email"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              placeholder="name@business.com"
              aria-invalid={Boolean(fieldErrors.email)}
              className={`mt-1.5 w-full rounded-xl border bg-white px-3.5 py-2.5 text-sm text-dark placeholder:text-muted focus:outline-none focus:ring-2 ${
                fieldErrors.email
                  ? 'border-danger focus:border-danger focus:ring-danger/20'
                  : 'border-gray-200 focus:border-primary focus:ring-primary/20'
              }`}
            />
            {fieldErrors.email && (
              <p className="mt-1 text-xs font-medium text-danger">{fieldErrors.email}</p>
            )}
          </div>

          <PasswordInput
            id="login-password"
            name="password"
            label="Password"
            value={password}
            onChange={(e) => setPassword(e.target.value)}
            placeholder="Enter your password"
            autoComplete="current-password"
            error={fieldErrors.password}
          />

          <div className="flex items-center justify-end">
            <Link
              to={ROUTES.FORGOT_PASSWORD}
              className="text-xs font-semibold text-primary hover:underline"
            >
              Forgot password?
            </Link>
          </div>

          <button
            type="submit"
            disabled={submitting}
            className="inline-flex w-full items-center justify-center gap-2 rounded-xl bg-primary px-4 py-2.5 text-sm font-semibold text-white shadow-sm transition hover:bg-primary-dark focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary disabled:opacity-60 cursor-pointer"
          >
            {submitting ? (
              <>
                <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />
                Signing In...
              </>
            ) : (
              <>
                <LogIn className="h-4 w-4" aria-hidden="true" />
                Sign In
              </>
            )}
          </button>
        </form>

        <p className="mt-6 text-center text-xs text-muted sm:text-sm">
          New to FreshBulk?{' '}
          <Link to={ROUTES.REGISTER} className="font-semibold text-primary hover:underline">
            Create Account
          </Link>
        </p>
      </div>
    </AuthLayout>
  );
}
