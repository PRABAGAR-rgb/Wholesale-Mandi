const STATUS_STYLES = {
  APPROVED: 'bg-emerald-50 text-emerald-700 border-emerald-200',
  VERIFIED: 'bg-emerald-50 text-emerald-700 border-emerald-200',
  VALID: 'bg-emerald-50 text-emerald-700 border-emerald-200',
  PENDING_VERIFICATION: 'bg-amber-50 text-amber-800 border-amber-200',
  UNDER_REVIEW: 'bg-amber-50 text-amber-800 border-amber-200',
  EXPIRING_SOON: 'bg-amber-50 text-amber-800 border-amber-200',
  DRAFT: 'bg-blue-50 text-blue-700 border-blue-200',
  INCOMPLETE: 'bg-blue-50 text-blue-700 border-blue-200',
  REJECTED: 'bg-red-50 text-danger border-red-200',
  EXPIRED: 'bg-red-50 text-danger border-red-200',
  REPLACEMENT_REQUIRED: 'bg-orange-50 text-orange-800 border-orange-200',
  ACTION_REQUIRED: 'bg-orange-50 text-orange-800 border-orange-200',
  NOT_SUBMITTED: 'bg-gray-100 text-muted border-gray-200',
  NOT_STARTED: 'bg-gray-100 text-muted border-gray-200',
};

export default function DocumentStatusBadge({ status, label }) {
  const normalized = status || 'NOT_SUBMITTED';
  const style = STATUS_STYLES[normalized] || 'bg-gray-100 text-muted border-gray-200';
  const text = label || normalized.replaceAll('_', ' ');

  return (
    <span className={`inline-flex items-center rounded-full border px-2.5 py-0.5 text-[11px] font-semibold ${style}`}>
      {text}
    </span>
  );
}
