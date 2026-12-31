import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { CheckCircle2, Loader2, LogOut, ShieldAlert } from 'lucide-react';
import AuthLayout from '../../components/auth/AuthLayout';
import AuthError from '../../components/auth/AuthError';
import PasswordInput from '../../components/auth/PasswordInput';
import PasswordStrength from '../../components/auth/PasswordStrength';
import { authService } from '../../services/authService';
import { useAuth } from '../../hooks/useAuth';
import { ROUTES } from '../../constants/routes';

export default function ChangePassword() {
  const { user, logout } = useAuth();
  const navigate = useNavigate();

  const [currentPassword, setCurrentPassword] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [success, setSuccess] = useState(false);

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    if (!currentPassword) {
      setError('Current password is required.');
      return;
    }
    if (newPassword.length < 12) {
      setError('New password must be at least 12 characters.');
      return;
    }
    if (newPassword !== confirmPassword) {
      setError('New password and confirmation do not match.');
      return;
    }

    setSubmitting(true);
    try {
      await authService.changePassword({ currentPassword, newPassword, confirmPassword });
      setSuccess(true);
      await logout();
      setTimeout(() => navigate(ROUTES.LOGIN, { replace: true }), 1200);
    } catch (err) {
      setError(err?.message || 'Unable to change password.');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <AuthLayout showSplitHero={false}>
      <div className="mx-auto w-full max-w-md rounded-2xl border border-gray-100 bg-white p-6 shadow-sm sm:p-8">
        <div className="flex items-center justify-between gap-2">
          <h1 className="font-display text-2xl font-bold text-dark">Change Password</h1>
          <button
            type="button"
            onClick={async () => {
              await logout();
              navigate(ROUTES.LOGIN);
            }}
            className="inline-flex items-center gap-1 text-xs font-semibold text-danger hover:underline cursor-pointer"
          >
            <LogOut className="h-3.5 w-3.5" aria-hidden="true" />
            Logout
          </button>
        </div>

        {user?.passwordChangeRequired && (
          <div className="mt-4 flex items-start gap-2.5 rounded-xl border border-amber-200 bg-amber-50 p-3.5 text-xs text-amber-900">
            <ShieldAlert className="mt-0.5 h-4 w-4 shrink-0 text-accent" aria-hidden="true" />
            <p>
              <strong>Password Change Required:</strong> You must update your initial password before accessing other platform features.
            </p>
          </div>
        )}

        {success ? (
          <div className="mt-6 rounded-xl border border-emerald-200 bg-mint-bg p-4 text-sm text-primary">
            <div className="flex items-center gap-2">
              <CheckCircle2 className="h-5 w-5 text-secondary" aria-hidden="true" />
              <span>Password updated. Redirecting to login...</span>
            </div>
          </div>
        ) : (
          <form onSubmit={handleSubmit} noValidate className="mt-6 space-y-4">
            <AuthError message={error} />
            <PasswordInput
              id="chg-current"
              name="currentPassword"
              label="Current Password"
              value={currentPassword}
              onChange={(e) => setCurrentPassword(e.target.value)}
              autoComplete="current-password"
            />
            <div>
              <PasswordInput
                id="chg-new"
                name="newPassword"
                label="New Password (min 12 characters)"
                value={newPassword}
                onChange={(e) => setNewPassword(e.target.value)}
                autoComplete="new-password"
              />
              <PasswordStrength password={newPassword} />
            </div>
            <PasswordInput
              id="chg-confirm"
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
              {submitting ? 'Updating...' : 'Update Password'}
            </button>
          </form>
        )}
      </div>
    </AuthLayout>
  );
}
