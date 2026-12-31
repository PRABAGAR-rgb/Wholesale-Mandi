import { Link } from 'react-router-dom';
import { MailWarning } from 'lucide-react';
import { ROUTES } from '../../constants/routes';

export default function EmailVerificationBanner({ email, visible = true }) {
  if (!visible) return null;
  const target = email ? `${ROUTES.VERIFY_EMAIL}?email=${encodeURIComponent(email)}` : ROUTES.VERIFY_EMAIL;

  return (
    <div className="flex flex-wrap items-center justify-between gap-3 rounded-2xl border border-amber-200 bg-amber-50 px-4 py-3 text-xs text-amber-900 sm:text-sm">
      <div className="flex items-center gap-2.5">
        <MailWarning className="h-4 w-4 shrink-0 text-amber-700" aria-hidden="true" />
        <span>
          Your email address requires OTP verification before full marketplace access.
        </span>
      </div>
      <Link
        to={target}
        className="rounded-lg bg-amber-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-amber-700"
      >
        Verify Email
      </Link>
    </div>
  );
}
