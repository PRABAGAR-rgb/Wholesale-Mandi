import { Link } from 'react-router-dom';
import { Clock, MailWarning, XCircle } from 'lucide-react';
import AuthLayout from '../../components/auth/AuthLayout';
import { useAuth } from '../../hooks/useAuth';
import { ROUTES } from '../../constants/routes';

export default function PendingApproval() {
  const { pendingApprovalInfo } = useAuth();
  const errorCode = pendingApprovalInfo?.errorCode || 'ACCOUNT_PENDING_APPROVAL';
  const isRejected = errorCode === 'ACCOUNT_REJECTED';
  const isEmailNotVerified = errorCode === 'EMAIL_NOT_VERIFIED';

  let heading = 'Account Pending Approval';
  let description =
    'Your email address has been successfully verified. Your account is awaiting administrator approval.';
  let iconClass = 'bg-amber-50 text-accent';

  if (isRejected) {
    heading = 'Application Rejected';
    description =
      pendingApprovalInfo?.message || 'Your wholesale business application was not approved.';
    iconClass = 'bg-red-50 text-danger';
  } else if (isEmailNotVerified) {
    heading = 'Verify Your Email';
    description =
      pendingApprovalInfo?.message || 'Please verify your registered email address before signing in.';
    iconClass = 'bg-mint-bg text-primary';
  }

  const verifyEmailTarget = pendingApprovalInfo?.email
    ? `${ROUTES.VERIFY_EMAIL}?email=${encodeURIComponent(pendingApprovalInfo.email)}`
    : ROUTES.VERIFY_EMAIL;

  return (
    <AuthLayout showSplitHero={false}>
      <div className="mx-auto w-full max-w-lg rounded-2xl border border-gray-100 bg-white p-8 text-center shadow-sm">
        <span className={`mx-auto flex h-14 w-14 items-center justify-center rounded-2xl ${iconClass}`}>
          {isRejected ? (
            <XCircle className="h-7 w-7" aria-hidden="true" />
          ) : isEmailNotVerified ? (
            <MailWarning className="h-7 w-7" aria-hidden="true" />
          ) : (
            <Clock className="h-7 w-7" aria-hidden="true" />
          )}
        </span>

        <h1 className="mt-4 font-display text-2xl font-bold text-dark">{heading}</h1>

        <p className="mt-2 text-sm text-muted">{description}</p>

        {!isRejected && !isEmailNotVerified && (
          <p className="mt-2 text-xs text-muted">
            Supplier and Delivery Partner accounts require one-time administrator approval before
            dashboard access is enabled.
          </p>
        )}

        {pendingApprovalInfo?.rejectionReason && (
          <div className="mt-4 rounded-xl border border-red-200 bg-red-50 p-3.5 text-left text-xs text-danger">
            <strong>Reason:</strong> {pendingApprovalInfo.rejectionReason}
          </div>
        )}

        <div className="mt-6 flex flex-wrap justify-center gap-3">
          {isEmailNotVerified && (
            <Link
              to={verifyEmailTarget}
              className="rounded-xl bg-primary px-5 py-2.5 text-sm font-semibold text-white hover:bg-primary-dark"
            >
              Verify Email
            </Link>
          )}
          <Link
            to={ROUTES.LOGIN}
            className={
              isEmailNotVerified
                ? 'rounded-xl border border-emerald-200 px-5 py-2.5 text-sm font-semibold text-primary hover:bg-mint-bg'
                : 'rounded-xl bg-primary px-5 py-2.5 text-sm font-semibold text-white hover:bg-primary-dark'
            }
          >
            Back to Login
          </Link>
        </div>
      </div>
    </AuthLayout>
  );
}
