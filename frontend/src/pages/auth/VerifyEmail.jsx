import { useMemo, useState } from 'react';
import { Link, useLocation, useSearchParams } from 'react-router-dom';
import { ArrowLeft, CheckCircle2, Loader2, MailCheck } from 'lucide-react';
import AuthLayout from '../../components/auth/AuthLayout';
import AuthError from '../../components/auth/AuthError';
import OtpInput from '../../components/auth/OtpInput';
import ResendCountdown from '../../components/auth/ResendCountdown';
import { useCountdown } from '../../hooks/useCountdown';
import { emailService } from '../../services/emailService';
import { ROUTES } from '../../constants/routes';
import { isValidEmail } from '../../utils/validation';

function maskEmailAddress(raw) {
  if (!raw || !raw.includes('@')) return raw || '';
  const [local, domain] = raw.trim().split('@');
  if (local.length <= 2) return `${local[0] || '*'}***@${domain}`;
  return `${local.slice(0, 2)}***@${domain}`;
}

export default function VerifyEmail() {
  const location = useLocation();
  const [searchParams] = useSearchParams();
  const initialToken = searchParams.get('token') || '';
  const initialEmail = searchParams.get('email') || '';
  const initialJustSent = Boolean(location.state?.justSent || searchParams.get('sent') === '1');

  const [email, setEmail] = useState(initialEmail);
  const [otp, setOtp] = useState('');
  const [token, setToken] = useState(initialToken);
  const [useTokenMode, setUseTokenMode] = useState(Boolean(initialToken));

  const [verifying, setVerifying] = useState(false);
  const [resending, setResending] = useState(false);
  const [verificationOutcome, setVerificationOutcome] = useState(null);
  const [resendMsg, setResendMsg] = useState('');
  const [error, setError] = useState('');
  const loginNotice = location.state?.fromLogin ? location.state?.message : '';

  const { secondsLeft, restart } = useCountdown(initialJustSent ? 60 : 0);
  const maskedRecipient = useMemo(() => maskEmailAddress(email), [email]);

  const handleVerify = async (e) => {
    e.preventDefault();
    if (verifying) return;
    setError('');

    if (useTokenMode) {
      if (!token.trim()) {
        setError('Verification token is required.');
        return;
      }
    } else {
      if (!isValidEmail(email)) {
        setError('Please enter your registered email address.');
        return;
      }
      if (!/^\d{6}$/.test(otp)) {
        setError('Please enter the 6-digit verification OTP.');
        return;
      }
    }

    setVerifying(true);
    try {
      const res = await emailService.verifyOtp(
        useTokenMode
          ? { token: token.trim() }
          : { email: email.trim(), otp }
      );
      const data = res?.data || {};
      setVerificationOutcome({
        accountStatus: data.accountStatus || 'ACTIVE',
        alreadyVerified: Boolean(data.alreadyVerified),
        requiresAdminApproval: Boolean(
          data.requiresAdminApproval ?? (data.accountStatus && data.accountStatus !== 'ACTIVE')
        ),
        message: res?.message || '',
      });
    } catch (err) {
      if (err?.isNetworkError) {
        setError('Unable to reach the FreshBulk server. Check your connection and try again.');
      } else if (err?.status === 503) {
        setError('Email verification service is temporarily unavailable. Please try again shortly.');
      } else {
        setError(err?.message || 'Unable to verify your email address.');
      }
    } finally {
      setVerifying(false);
    }
  };

  const handleResend = async () => {
    setError('');
    setResendMsg('');
    if (!isValidEmail(email)) {
      setError('Please enter a valid email address before resending the OTP.');
      return;
    }
    setResending(true);
    try {
      await emailService.resendOtp(email.trim());
      setResendMsg(
        'If your account is eligible, a verification code will be sent to your registered email. Please check your inbox and Spam folder.'
      );
      restart(60);
    } catch (err) {
      if (err?.isNetworkError) {
        setError('Network connection failure while requesting a verification OTP. Please try again.');
      } else if (err?.status === 503) {
        setError('Verification email service is temporarily unavailable. Please try again shortly.');
      } else {
        setError(err?.message || 'Unable to resend verification OTP right now.');
      }
    } finally {
      setResending(false);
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
          <span className="flex h-11 w-11 items-center justify-center rounded-xl bg-mint-bg text-primary">
            <MailCheck className="h-6 w-6" aria-hidden="true" />
          </span>
          <div>
            <h1 className="font-display text-xl font-bold text-dark">Verify Your Email</h1>
            <p className="text-xs text-muted">
              {maskedRecipient
                ? `Enter the 6-digit OTP sent to ${maskedRecipient}`
                : 'Enter your registered email and 6-digit verification OTP'}
            </p>
          </div>
        </div>

        <div className="mt-4">
          <AuthError message={error} />
        </div>

        {loginNotice && !verificationOutcome && !error && (
          <p className="mt-3 rounded-xl border border-amber-200 bg-amber-50 px-3.5 py-2.5 text-xs font-medium text-amber-800">
            {loginNotice} Request a fresh OTP below if your previous code expired.
          </p>
        )}

        {resendMsg && (
          <p className="mt-3 rounded-xl border border-emerald-200 bg-mint-bg px-3.5 py-2.5 text-xs font-medium text-primary">
            {resendMsg}
          </p>
        )}

        {verificationOutcome ? (
          <div className="mt-5 space-y-4">
            <div className="rounded-xl border border-emerald-200 bg-mint-bg p-4 text-sm text-primary">
              <div className="flex items-start gap-2.5">
                <CheckCircle2 className="mt-0.5 h-5 w-5 shrink-0 text-secondary" aria-hidden="true" />
                <div>
                  <p className="font-semibold">
                    {verificationOutcome.alreadyVerified
                      ? 'Email Already Verified'
                      : 'Email verified successfully!'}
                  </p>
                  <p className="mt-1 text-xs">
                    {verificationOutcome.alreadyVerified
                      ? verificationOutcome.requiresAdminApproval ||
                        verificationOutcome.accountStatus !== 'ACTIVE'
                        ? 'Your email address is already verified. No new verification is needed — your supplier or delivery partner account is awaiting administrator approval.'
                        : 'Your email address is already verified. You do not need to verify it again — please sign in to continue.'
                      : verificationOutcome.accountStatus === 'ACTIVE'
                        ? 'Your wholesale buyer account is now active. You do not need to verify your email again during future login attempts.'
                        : 'Your email is verified. You will not be asked to verify it again; your supplier or delivery partner account remains pending administrator approval.'}
                  </p>
                </div>
              </div>
            </div>
            <Link
              to={ROUTES.LOGIN}
              className="block w-full rounded-xl bg-primary px-4 py-2.5 text-center text-sm font-semibold text-white hover:bg-primary-dark"
            >
              {verificationOutcome.alreadyVerified ? 'Continue to Login' : 'Proceed to Login'}
            </Link>
          </div>
        ) : (
          <form onSubmit={handleVerify} noValidate className="mt-5 space-y-4">
            {!useTokenMode ? (
              <>
                <div>
                  <label htmlFor="verify-email-input" className="block text-xs font-semibold text-dark sm:text-sm">
                    Registered Email
                  </label>
                  <input
                    id="verify-email-input"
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
                  label="6-Digit Verification OTP (valid 10 minutes)"
                />
              </>
            ) : (
              <div>
                <label htmlFor="verify-token" className="block text-xs font-semibold text-dark sm:text-sm">
                  Verification Token
                </label>
                <input
                  id="verify-token"
                  type="text"
                  value={token}
                  onChange={(e) => setToken(e.target.value)}
                  placeholder="Paste verification token"
                  className="mt-1.5 w-full rounded-xl border border-gray-200 px-3.5 py-2.5 text-sm focus:border-primary focus:outline-none focus:ring-2 focus:ring-primary/20"
                />
              </div>
            )}

            <button
              type="submit"
              disabled={verifying}
              className="inline-flex w-full items-center justify-center gap-2 rounded-xl bg-primary px-4 py-2.5 text-sm font-semibold text-white hover:bg-primary-dark disabled:opacity-60 cursor-pointer"
            >
              {verifying && <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />}
              {verifying ? 'Verifying...' : 'Verify Email'}
            </button>

            <div className="flex flex-wrap items-center justify-between gap-2 pt-2 border-t border-gray-100">
              {!useTokenMode ? (
                <ResendCountdown
                  secondsLeft={secondsLeft}
                  isResending={resending}
                  onResend={handleResend}
                />
              ) : (
                <span />
              )}
              <button
                type="button"
                onClick={() => {
                  setError('');
                  setUseTokenMode((prev) => !prev);
                }}
                className="text-xs font-medium text-muted hover:text-primary cursor-pointer"
              >
                {useTokenMode ? 'Use 6-digit OTP instead' : 'Have a verification token?'}
              </button>
            </div>
          </form>
        )}
      </div>
    </AuthLayout>
  );
}
