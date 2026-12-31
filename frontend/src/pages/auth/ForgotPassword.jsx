import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { ArrowLeft, KeyRound, Loader2 } from 'lucide-react';
import AuthLayout from '../../components/auth/AuthLayout';
import AuthError from '../../components/auth/AuthError';
import { passwordResetService } from '../../services/passwordResetService';
import { ROUTES } from '../../constants/routes';
import { isValidEmail } from '../../utils/validation';

export default function ForgotPassword() {
  const navigate = useNavigate();
  const [email, setEmail] = useState('');
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const handleSubmit = async (e) => {
    e.preventDefault();
    if (submitting) return;
    setError('');
    if (!isValidEmail(email)) {
      setError('Please enter a valid email address.');
      return;
    }
    setSubmitting(true);
    try {
      const normalized = email.trim();
      const res = await passwordResetService.requestResetOtp(normalized);
      navigate(ROUTES.VERIFY_RESET_OTP, {
        state: {
          email: normalized,
          noticeMessage:
            res?.message ||
            'If an eligible account exists for this email address, password reset instructions will be sent.',
        },
      });
    } catch (err) {
      setError(err?.message || 'Unable to process request right now.');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <AuthLayout showSplitHero={false}>
      <div className="mx-auto w-full max-w-md rounded-2xl border border-gray-100 bg-white p-6 shadow-sm sm:p-8">
        <Link
          to={ROUTES.LOGIN}
          className="inline-flex items-center gap-1.5 text-xs font-semibold text-primary hover:underline"
        >
          <ArrowLeft className="h-3.5 w-3.5" aria-hidden="true" />
          Back to Login
        </Link>

        <div className="mt-4 flex items-center gap-3">
          <span className="flex h-10 w-10 items-center justify-center rounded-xl bg-mint-bg text-primary">
            <KeyRound className="h-5 w-5" aria-hidden="true" />
          </span>
          <div>
            <p className="text-[11px] font-bold uppercase tracking-wider text-primary">Step 1 of 3</p>
            <h1 className="font-display text-xl font-bold text-dark">Forgot Password</h1>
          </div>
        </div>

        <p className="mt-2 text-sm text-muted">
          Enter your registered email address to receive a 10-minute single-use password reset OTP.
        </p>

        <form onSubmit={handleSubmit} noValidate className="mt-6 space-y-4">
          <AuthError message={error} />
          <div>
            <label htmlFor="forgot-email" className="block text-xs font-semibold text-dark sm:text-sm">
              Registered Email
            </label>
            <input
              id="forgot-email"
              type="email"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              placeholder="name@business.com"
              className="mt-1.5 w-full rounded-xl border border-gray-200 px-3.5 py-2.5 text-sm focus:border-primary focus:outline-none focus:ring-2 focus:ring-primary/20"
            />
          </div>
          <button
            type="submit"
            disabled={submitting}
            className="inline-flex w-full items-center justify-center gap-2 rounded-xl bg-primary px-4 py-2.5 text-sm font-semibold text-white hover:bg-primary-dark disabled:opacity-60 cursor-pointer"
          >
            {submitting && <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />}
            {submitting ? 'Sending OTP...' : 'Send Reset OTP'}
          </button>
        </form>
      </div>
    </AuthLayout>
  );
}
