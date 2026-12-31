import { CheckCircle2, Clock, FileWarning, XCircle } from 'lucide-react';
import DocumentStatusBadge from './DocumentStatusBadge';

function findSlotStatus(documents = [], type, required) {
  if (type === 'AADHAAR_CARD') {
    const aadhaar = documents.filter((d) => d.documentType === 'AADHAAR_CARD');
    const alt = documents.filter((d) => d.documentType === 'ALT_GOVERNMENT_ID');
    const list = aadhaar.length > 0 ? aadhaar : alt;
    const primary = list.find((d) => d.documentSide === 'FRONT' || d.documentSide === 'SINGLE') || list[0];
    return { label: aadhaar.length > 0 ? 'Identity Document (Masked Aadhaar)' : 'Alternative Govt ID', status: primary?.verificationStatus || 'NOT_SUBMITTED', required };
  }
  const list = documents.filter((d) => d.documentType === type);
  const primary = list.find((d) => d.documentSide === 'FRONT' || d.documentSide === 'SINGLE') || list[0];
  const labels = {
    PAN_CARD: 'PAN Card',
    DRIVING_LICENCE: 'Driving Licence',
  };
  return { label: labels[type] || type.replaceAll('_', ' '), status: primary?.verificationStatus || 'NOT_SUBMITTED', required };
}

export default function KycProgressIndicator({ progress, policy, documents = [] }) {
  if (!progress) return null;

  const slots = [
    findSlotStatus(documents, 'AADHAAR_CARD', policy?.requireAadhaarOrAltId),
    findSlotStatus(documents, 'PAN_CARD', policy?.requirePan),
    findSlotStatus(documents, 'DRIVING_LICENCE', policy?.requireDrivingLicence),
  ].filter((s) => s.required || s.status !== 'NOT_SUBMITTED');

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-2 text-xs">
        <span className="font-semibold text-dark">
          Verification Progress: {progress.approvedCount} of {progress.requiredCount} required documents approved
        </span>
        <span className="font-bold text-primary">{progress.completionPercent}%</span>
      </div>

      <div className="h-2.5 w-full overflow-hidden rounded-full bg-gray-100">
        <div
          className="h-full rounded-full bg-primary transition-all duration-300"
          style={{ width: `${progress.completionPercent || 0}%` }}
        />
      </div>

      <div className="grid grid-cols-2 gap-2.5 sm:grid-cols-4 text-xs">
        <div className="rounded-xl bg-mint-bg/60 p-2.5">
          <p className="text-muted">Approved</p>
          <p className="mt-0.5 font-bold text-primary">{progress.approvedCount}</p>
        </div>
        <div className="rounded-xl bg-amber-50/70 p-2.5">
          <p className="text-muted">Pending</p>
          <p className="mt-0.5 font-bold text-amber-800">{progress.pendingCount}</p>
        </div>
        <div className="rounded-xl bg-red-50/70 p-2.5">
          <p className="text-muted">Rejected / Replace</p>
          <p className="mt-0.5 font-bold text-danger">
            {(progress.rejectedCount || 0) + (progress.replacementRequiredCount || 0)}
          </p>
        </div>
        <div className="rounded-xl bg-gray-50 p-2.5">
          <p className="text-muted">Expired</p>
          <p className="mt-0.5 font-bold text-dark">{progress.expiredCount}</p>
        </div>
      </div>

      <ul className="divide-y divide-gray-100 rounded-xl border border-gray-100 bg-white">
        {slots.map((slot) => (
          <li key={slot.label} className="flex items-center justify-between gap-2 px-3.5 py-2.5 text-xs">
            <span className="flex items-center gap-2 font-medium text-dark">
              {slot.status === 'APPROVED' ? (
                <CheckCircle2 className="h-4 w-4 text-secondary" />
              ) : slot.status === 'REJECTED' || slot.status === 'EXPIRED' || slot.status === 'REPLACEMENT_REQUIRED' ? (
                <XCircle className="h-4 w-4 text-danger" />
              ) : slot.status === 'PENDING_VERIFICATION' || slot.status === 'UNDER_REVIEW' ? (
                <Clock className="h-4 w-4 text-amber-600" />
              ) : (
                <FileWarning className="h-4 w-4 text-muted" />
              )}
              {slot.label}
              {!slot.required && <span className="text-[11px] text-muted">(Optional)</span>}
            </span>
            <DocumentStatusBadge status={slot.status} />
          </li>
        ))}
      </ul>
    </div>
  );
}
