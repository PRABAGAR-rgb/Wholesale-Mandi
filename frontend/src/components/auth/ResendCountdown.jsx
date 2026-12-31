import { RefreshCw } from 'lucide-react';

export default function ResendCountdown({ secondsLeft, isResending, onResend, label = 'Resend OTP' }) {
  const disabled = isResending || secondsLeft > 0;
  return (
    <button
      type="button"
      onClick={onResend}
      disabled={disabled}
      className="inline-flex items-center gap-1.5 text-xs font-semibold text-primary transition hover:underline disabled:cursor-not-allowed disabled:text-muted disabled:no-underline cursor-pointer"
    >
      <RefreshCw className={`h-3.5 w-3.5 ${isResending ? 'animate-spin' : ''}`} aria-hidden="true" />
      {isResending
        ? 'Sending...'
        : secondsLeft > 0
          ? `${label} (${secondsLeft}s)`
          : label}
    </button>
  );
}
