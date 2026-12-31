import { useMemo, useState } from 'react';
import { Link, useLocation, useNavigate, useSearchParams } from 'react-router-dom';
import { ArrowLeft, Loader2, ShieldCheck } from 'lucide-react';
import AuthLayout from '../../components/auth/AuthLayout';
import AuthError from '../../components/auth/AuthError';
import OtpInput from '../../components/auth/OtpInput';
import ResendCountdown from '../../components/auth/ResendCountdown';
import { useCountdown } from '../../hooks/useCountdown';
import { passwordResetService } from '../../services/passwordResetService';
import { ROUTES } from '../../constants/routes';
import { isValidEmail } from '../../utils/validation';

function maskEmail(raw) {
  if (!raw || !raw.includes('@')) return raw || '';
  const [local, domain] = raw.trim().split('@');
  if (local.length <= 2) return `${local[0] || '*'}***@${domain}`;
  return `${local.slice(0, 2)}***@${domain}`;
}

export default function VerifyResetOtp() {
  const location = useLocation();
  const [searchParams] = useSearchParams();
  const navigate = useNavigate();

  const initialEmail = location.state?.email || searchParams.get('email') || '';
  const noticeMessage = location.state?.noticeMessage || '';

  const [email, setEmail] = useState(initialEmail);
  const [otp, setOtp] = useState('');
  const [verifying, setVerifying] = useState(false);
  const [resending, setResending] = useState(false);
  const [resendInfo, setResendInfo] = useState('');
  const [error, setError] = useState('');

  const { secondsLeft, restart } = useCountdown(initialEmail ? 60 : 0);
  const masked = useMemo(() => maskEmail(email), [email]);

  const handleSubmit = async (e) => {
    e.preventDefault();
    if (verifying) return;
    setError('');

    if (!isValidEmail(email)) {
      setError('Please enter your registered email address.');
      return;
    }
    if (!/^\d{6}$/.test(otp)) {
      setError('Please enter the 6-digit password reset OTP.');
      return;
    }

    setVerifying(true);
    try {
      const normalized = email.trim();
      const res = await passwordResetService.verifyResetOtp({ email: normalized, otp });
      const resetToken = res?.data?.resetToken;
      if (!resetToken) {
        throw new Error('Reset authorization token was not returned.');
      }
      // Keep sensitive single-use resetToken strictly in router memory state (never localStorage)
      navigate(ROUTES.RESET_PASSWORD, {
        replace: true,
        state: { resetToken, email: normalized },
      });
    } catch (err) {
      setError(err?.message || 'Unable to verify password reset OTP.');
    } finally {
      setVerifying(false);
    }
  };

  const handleResend = async () => {
    setError('');
    setResendInfo('');
    if (!isValidEmail(email)) {
      setError('Please enter a valid email address first.');
      return;
    }
    setResending(true);
    try {
      const res = await passwordResetService.requestResetOtp(email.trim());
      setResendInfo(res?.message || 'If an eligible account exists, a new reset OTP has been sent.');
      restart(60);
    } catch (err) {
      setError(err?.message || 'Unable to resend reset OTP.');
    } finally {
      setResending(false);
    }
  };

  return (
    <AuthLayout showSplitHero={false}>
      <div className="mx-auto w-full max-w-md rounded-2xl border border-gray-100 bg-white p-6 shadow-sm sm:p-8">
        <Link
          to={ROUTES.FORGOT_PASSWORD}
          className="inline-flex items-center gap-1.5 text-xs font-semibold text-primary hover:underline"
        >
          <ArrowLeft className="h-3.5 w-3.5" aria-hidden="true" />
          Back to Email Entry
        </Link>

        <div className="mt-4 flex items-center gap-3">
          <span className="flex h-10 w-10 items-center justify-center rounded-xl bg-mint-bg text-primary">
            <ShieldCheck className="h-5 w-5" aria-hidden="true" />
          </span>
          <div>
            <p className="text-[11px] font-bold uppercase tracking-wider text-primary">Step 2 of 3</p>
            <h1 className="font-display text-xl font-bold text-dark">Verify Reset OTP</h1>
          </div>
        </div>

        {(noticeMessage || resendInfo) && (
          <p className="mt-4 rounded-xl border border-emerald-200 bg-mint-bg px-3.5 py-2.5 text-xs text-primary">
            {resendInfo || noticeMessage}
            {masked ? ` (${masked})` : ''}
          </p>
        )}

        <form onSubmit={handleSubmit} noValidate className="mt-5 space-y-4">
          <AuthError message={error} />

          <div>
            <label htmlFor="reset-otp-email" className="block text-xs font-semibold text-dark sm:text-sm">
              Registered Email
            </label>
            <input
              id="reset-otp-email"
              type="email"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              placeholder="name@business.com"
              className="mt-1.5 w-full rounded-xl border border-gray-200 px-3.5 py-2.5 text-sm focus:border-primary focus:outline-none focus:ring-2 focus:ring-primary/20"
            />
          </div>

          <OtpInput
            value={otp}
            onChange={setOtp}
            disabled={verifying}
            hasError={Boolean(error)}
            label="6-Digit Password Reset OTP"
          />

          <button
            type="submit"
            disabled={verifying}
            className="inline-flex w-full items-center justify-center gap-2 rounded-xl bg-primary px-4 py-2.5 text-sm font-semibold text-white hover:bg-primary-dark disabled:opacity-60 cursor-pointer"
          >
            {verifying && <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />}
            {verifying ? 'Verifying OTP...' : 'Continue to New Password'}
          </button>

          <div className="flex items-center justify-between pt-2 border-t border-gray-100">
            <ResendCountdown
              secondsLeft={secondsLeft}
              isResending={resending}
              onResend={handleResend}
              label="Resend Reset OTP"
            />
            <Link to={ROUTES.LOGIN} className="text-xs font-medium text-muted hover:text-primary">
              Back to Login
            </Link>
          </div>
        </form>
      </div>
    </AuthLayout>
  );
}
