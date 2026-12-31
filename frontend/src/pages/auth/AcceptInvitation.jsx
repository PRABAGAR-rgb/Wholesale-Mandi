import { useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { CheckCircle2, Loader2, ShieldCheck } from 'lucide-react';
import AuthLayout from '../../components/auth/AuthLayout';
import AuthError from '../../components/auth/AuthError';
import PasswordInput from '../../components/auth/PasswordInput';
import PasswordStrength from '../../components/auth/PasswordStrength';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import { passwordResetService } from '../../services/passwordResetService';
import { ROUTES } from '../../constants/routes';

export default function AcceptInvitation() {
  const [searchParams] = useSearchParams();
  const token = searchParams.get('token') || '';

  const [validating, setValidating] = useState(Boolean(token));
  const [maskedEmail, setMaskedEmail] = useState('');
  const [validationError, setValidationError] = useState('');

  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [submitError, setSubmitError] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [activated, setActivated] = useState(false);

  useEffect(() => {
    if (!token) {
      setValidationError('Invitation token is missing.');
      setValidating(false);
      return undefined;
    }
    const controller = new AbortController();
    (async () => {
      try {
        const res = await passwordResetService.validateInvitation(token, controller.signal);
        setMaskedEmail(res?.data?.maskedEmail || '');
      } catch (err) {
        if (!err?.isCanceled) {
          setValidationError(err?.message || 'This administrator invitation link is invalid or expired.');
        }
      } finally {
        if (!controller.signal.aborted) {
          setValidating(false);
        }
      }
    })();
    return () => controller.abort();
  }, [token]);

  const handleSubmit = async (e) => {
    e.preventDefault();
    if (submitting) return;
    setSubmitError('');

    if (newPassword.length < 12) {
      setSubmitError('Password must be at least 12 characters.');
      return;
    }
    if (newPassword !== confirmPassword) {
      setSubmitError('Passwords do not match.');
      return;
    }

    setSubmitting(true);
    try {
      await passwordResetService.acceptInvitation({ token, newPassword, confirmPassword });
      setActivated(true);
    } catch (err) {
      setSubmitError(err?.message || 'Unable to activate administrator account.');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <AuthLayout showSplitHero={false}>
      <div className="mx-auto w-full max-w-md rounded-2xl border border-gray-100 bg-white p-6 shadow-sm sm:p-8">
        <div className="flex items-center gap-3">
          <span className="flex h-10 w-10 items-center justify-center rounded-xl bg-mint-bg text-primary">
            <ShieldCheck className="h-5 w-5" aria-hidden="true" />
          </span>
          <div>
            <h1 className="font-display text-xl font-bold text-dark">Administrator Invitation</h1>
            <p className="text-xs text-muted">
              {maskedEmail ? `Activating account for ${maskedEmail}` : 'Set your password to activate'}
            </p>
          </div>
        </div>

        {validating ? (
          <div className="py-8">
            <LoadingSpinner label="Validating invitation link..." />
          </div>
        ) : validationError ? (
          <div className="mt-6 space-y-4">
            <AuthError message={validationError} />
            <Link
              to={ROUTES.LOGIN}
              className="block w-full rounded-xl border border-emerald-200 px-4 py-2.5 text-center text-sm font-semibold text-primary hover:bg-mint-bg"
            >
              Return to Login
            </Link>
          </div>
        ) : activated ? (
          <div className="mt-6 space-y-4">
            <div className="rounded-xl border border-emerald-200 bg-mint-bg p-4 text-sm text-primary">
              <div className="flex items-start gap-2.5">
                <CheckCircle2 className="mt-0.5 h-5 w-5 shrink-0 text-secondary" aria-hidden="true" />
                <p>Your administrator account is now active. Please sign in with your new password.</p>
              </div>
            </div>
            <Link
              to={ROUTES.LOGIN}
              className="block w-full rounded-xl bg-primary px-4 py-2.5 text-center text-sm font-semibold text-white hover:bg-primary-dark"
            >
              Proceed to Login
            </Link>
          </div>
        ) : (
          <form onSubmit={handleSubmit} noValidate className="mt-6 space-y-4">
            <AuthError message={submitError} />
            <div>
              <PasswordInput
                id="invite-new-password"
                name="newPassword"
                label="Choose Password (min 12 characters)"
                value={newPassword}
                onChange={(e) => setNewPassword(e.target.value)}
                autoComplete="new-password"
              />
              <PasswordStrength password={newPassword} />
            </div>
            <PasswordInput
              id="invite-confirm-password"
              name="confirmPassword"
              label="Confirm Password"
              value={confirmPassword}
              onChange={(e) => setConfirmPassword(e.target.value)}
              autoComplete="new-password"
            />
            <button
              type="submit"
              disabled={submitting}
              className="inline-flex w-full items-center justify-center gap-2 rounded-xl bg-primary px-4 py-2.5 text-sm font-semibold text-white hover:bg-primary-dark disabled:opacity-60 cursor-pointer"
            >
              {submitting && <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />}
              {submitting ? 'Activating Account...' : 'Activate Administrator Account'}
            </button>
          </form>
        )}
      </div>
    </AuthLayout>
  );
}
