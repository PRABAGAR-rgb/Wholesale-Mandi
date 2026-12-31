import { useState } from 'react';
import { Link, useLocation, useSearchParams } from 'react-router-dom';
import { CheckCircle2, Loader2, LockKeyhole } from 'lucide-react';
import AuthLayout from '../../components/auth/AuthLayout';
import AuthError from '../../components/auth/AuthError';
import PasswordInput from '../../components/auth/PasswordInput';
import PasswordStrength from '../../components/auth/PasswordStrength';
import { passwordResetService } from '../../services/passwordResetService';
import { ROUTES } from '../../constants/routes';

export default function ResetPassword() {
  const location = useLocation();
  const [searchParams] = useSearchParams();
  const urlToken = searchParams.get('token') || '';
  const stateResetToken = location.state?.resetToken || '';
  const isActivation = searchParams.get('mode') === 'activate';

  const [resetToken, setResetToken] = useState(stateResetToken || urlToken);
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [done, setDone] = useState(false);

  const hasAuthorizedToken = Boolean(stateResetToken || urlToken);

  const handleSubmit = async (e) => {
    e.preventDefault();
    if (submitting) return;
    setError('');

    if (!resetToken.trim()) {
      setError('Password reset authorization is missing. Please restart the OTP reset flow.');
      return;
    }
    if (newPassword.length < 12) {
      setError('Password must be at least 12 characters.');
      return;
    }
    if (newPassword !== confirmPassword) {
      setError('Passwords do not match.');
      return;
    }

    setSubmitting(true);
    try {
      await passwordResetService.resetPassword({
        resetToken: resetToken.trim(),
        token: resetToken.trim(),
        newPassword,
        confirmPassword,
      });
      setResetToken('');
      setDone(true);
    } catch (err) {
      setError(err?.message || 'Unable to reset password.');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <AuthLayout showSplitHero={false}>
      <div className="mx-auto w-full max-w-md rounded-2xl border border-gray-100 bg-white p-6 shadow-sm sm:p-8">
        <div className="flex items-center gap-3">
          <span className="flex h-10 w-10 items-center justify-center rounded-xl bg-mint-bg text-primary">
            <LockKeyhole className="h-5 w-5" aria-hidden="true" />
          </span>
          <div>
            {!isActivation && (
              <p className="text-[11px] font-bold uppercase tracking-wider text-primary">Step 3 of 3</p>
            )}
            <h1 className="font-display text-xl font-bold text-dark">
              {isActivation ? 'Activate Administrator Account' : 'Create New Password'}
            </h1>
          </div>
        </div>
        <p className="mt-2 text-sm text-muted">
          {isActivation
            ? 'Choose a strong password to activate your invited Arun Wholesale Mandi administrator account.'
            : 'Choose a strong new password (at least 12 characters). Existing sessions will be revoked.'}
        </p>

        {done ? (
          <div className="mt-6 space-y-4">
            <div className="rounded-xl border border-emerald-200 bg-mint-bg p-4 text-sm text-primary">
              <div className="flex items-start gap-2.5">
                <CheckCircle2 className="mt-0.5 h-5 w-5 shrink-0 text-secondary" aria-hidden="true" />
                <p>Your password has been updated and previous authentication sessions were signed out.</p>
              </div>
            </div>
            <Link
              to={ROUTES.LOGIN}
              className="block w-full rounded-xl bg-primary px-4 py-2.5 text-center text-sm font-semibold text-white hover:bg-primary-dark"
            >
              Return to Login
            </Link>
          </div>
        ) : !hasAuthorizedToken ? (
          <div className="mt-6 space-y-4">
            <AuthError message="Your reset authorization is missing or expired. Verify a 6-digit OTP first." />
            <Link
              to={ROUTES.FORGOT_PASSWORD}
              className="block w-full rounded-xl bg-primary px-4 py-2.5 text-center text-sm font-semibold text-white hover:bg-primary-dark"
            >
              Start Password Reset
            </Link>
          </div>
        ) : (
          <form onSubmit={handleSubmit} noValidate className="mt-6 space-y-4">
            <AuthError message={error} />
            <div>
              <PasswordInput
                id="reset-new-password"
                name="newPassword"
                label="New Password (min 12 characters)"
                value={newPassword}
                onChange={(e) => setNewPassword(e.target.value)}
                autoComplete="new-password"
              />
              <PasswordStrength password={newPassword} />
            </div>
            <PasswordInput
              id="reset-confirm-password"
              name="confirmPassword"
              label="Confirm New Password"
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
              {submitting ? 'Updating Password...' : 'Update Password'}
            </button>
          </form>
        )}
      </div>
    </AuthLayout>
  );
}
