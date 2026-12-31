import { CheckCircle2, Info, Send, ShieldCheck } from 'lucide-react';
import DocumentStatusBadge from './DocumentStatusBadge';
import KycProgressIndicator from './KycProgressIndicator';
import Button from '../common/Button';

export default function KycOverviewCard({
  kycSummary,
  submitting,
  onSubmitForReview,
  submitMessage,
  submitError,
}) {
  if (!kycSummary) return null;

  const hasDraft = kycSummary.documents?.some(
    (d) => d.verificationStatus === 'DRAFT' || d.verificationStatus === 'NOT_SUBMITTED'
  );

  return (
    <div className="rounded-2xl border border-emerald-200 bg-white p-6 shadow-sm space-y-5">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <div className="flex items-center gap-2">
            <ShieldCheck className="h-5 w-5 text-primary" aria-hidden="true" />
            <h2 className="font-display text-lg font-bold text-dark">KYC Verification Status</h2>
            <DocumentStatusBadge status={kycSummary.overallStatus} />
          </div>
          <p className="mt-1 text-xs text-muted">
            KYC status tracks your submitted identity and vehicle documents independently from email verification and account activation.
          </p>
        </div>

        <Button
          type="button"
          size="sm"
          disabled={!hasDraft || submitting}
          onClick={onSubmitForReview}
        >
          <Send className="h-4 w-4" aria-hidden="true" />
          {submitting ? 'Submitting KYC...' : hasDraft ? 'Submit Documents for Review' : 'All Uploads Submitted'}
        </Button>
      </div>

      <div className="grid grid-cols-1 gap-3 sm:grid-cols-3 text-xs">
        <div className="rounded-xl bg-surface p-3">
          <p className="text-muted">Submission Timestamp</p>
          <p className="mt-0.5 font-semibold text-dark">
            {kycSummary.submittedAt ? new Date(kycSummary.submittedAt).toLocaleString() : 'Not submitted yet'}
          </p>
        </div>
        <div className="rounded-xl bg-surface p-3">
          <p className="text-muted">Verified Timestamp</p>
          <p className="mt-0.5 font-semibold text-dark">
            {kycSummary.verifiedAt ? new Date(kycSummary.verifiedAt).toLocaleString() : 'Pending review completion'}
          </p>
        </div>
        <div className="rounded-xl bg-surface p-3">
          <p className="text-muted">Delivery Assignment Eligibility</p>
          <p className={`mt-0.5 font-semibold ${kycSummary.eligibleForNewAssignments ? 'text-primary' : 'text-danger'}`}>
            {kycSummary.eligibleForNewAssignments ? 'Eligible' : 'Action Required'}
          </p>
          <p className="mt-0.5 text-[11px] text-muted">{kycSummary.assignmentEligibilityNote}</p>
        </div>
      </div>

      <KycProgressIndicator
        progress={kycSummary.progress}
        policy={kycSummary.policy}
        documents={kycSummary.documents}
      />

      {submitMessage && (
        <p className="flex items-center gap-2 rounded-xl bg-mint-bg px-3.5 py-2.5 text-xs font-medium text-primary">
          <CheckCircle2 className="h-4 w-4 text-secondary" />
          {submitMessage}
        </p>
      )}
      {submitError && (
        <p role="alert" className="rounded-xl bg-red-50 px-3.5 py-2.5 text-xs font-medium text-danger">
          {submitError}
        </p>
      )}

      <div className="flex items-start gap-2.5 rounded-xl border border-emerald-100 bg-mint-bg/40 p-3.5 text-xs text-muted">
        <Info className="mt-0.5 h-4 w-4 shrink-0 text-primary" />
        <div className="space-y-1">
          <p className="font-semibold text-dark">Privacy &amp; Verification Notice</p>
          <p>{kycSummary.privacyNotice}</p>
          <p className="italic">{kycSummary.verificationDisclaimer}</p>
        </div>
      </div>
    </div>
  );
}
