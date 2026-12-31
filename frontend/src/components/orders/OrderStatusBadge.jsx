const ORDER_STYLES = {
  PLACED: 'bg-sky-50 text-sky-800 border-sky-200',
  CREATED: 'bg-sky-50 text-sky-800 border-sky-200',
  PENDING: 'bg-amber-50 text-amber-800 border-amber-200',
  PENDING_ASSIGNMENT: 'bg-amber-50 text-amber-800 border-amber-200',
  REQUESTED: 'bg-amber-50 text-amber-800 border-amber-200',
  AUTHORIZED: 'bg-blue-50 text-blue-800 border-blue-200',
  CONFIRMED: 'bg-emerald-50 text-emerald-800 border-emerald-200',
  APPROVED: 'bg-emerald-50 text-emerald-800 border-emerald-200',
  PROCESSING: 'bg-emerald-50 text-emerald-800 border-emerald-200',
  PACKED: 'bg-teal-50 text-teal-800 border-teal-200',
  READY_FOR_DISPATCH: 'bg-indigo-50 text-indigo-800 border-indigo-200',
  ASSIGNED: 'bg-indigo-50 text-indigo-800 border-indigo-200',
  ACCEPTED: 'bg-teal-50 text-teal-800 border-teal-200',
  PICKED_UP: 'bg-sky-50 text-sky-800 border-sky-200',
  IN_TRANSIT: 'bg-blue-50 text-blue-800 border-blue-200',
  OUT_FOR_DELIVERY: 'bg-purple-50 text-purple-800 border-purple-200',
  ARRIVED: 'bg-purple-100 text-purple-900 border-purple-300',
  DISPATCHED: 'bg-purple-50 text-purple-800 border-purple-200',
  DELIVERED: 'bg-emerald-100 text-emerald-900 border-emerald-300',
  COLLECTED: 'bg-emerald-100 text-emerald-900 border-emerald-300',
  CAPTURED: 'bg-emerald-100 text-emerald-900 border-emerald-300',
  PAID: 'bg-emerald-100 text-emerald-900 border-emerald-300',
  PROCESSED: 'bg-emerald-100 text-emerald-900 border-emerald-300',
  SETTLED: 'bg-emerald-100 text-emerald-900 border-emerald-300',
  MATCHED: 'bg-emerald-100 text-emerald-900 border-emerald-300',
  ISSUED: 'bg-emerald-50 text-emerald-800 border-emerald-200',
  PARTIALLY_REFUNDED: 'bg-amber-50 text-amber-800 border-amber-200',
  REFUNDED: 'bg-slate-100 text-slate-800 border-slate-300',
  RESCHEDULED: 'bg-amber-50 text-amber-800 border-amber-200',
  MISMATCH: 'bg-red-50 text-red-800 border-red-200',
  CANCELLED: 'bg-red-50 text-red-800 border-red-200',
  REJECTED: 'bg-red-50 text-red-800 border-red-200',
  EXPIRED: 'bg-gray-100 text-gray-700 border-gray-300',
  FAILED: 'bg-red-50 text-red-800 border-red-200',
  DELIVERY_FAILED: 'bg-red-50 text-red-800 border-red-200',
};

export default function OrderStatusBadge({ status, className = '' }) {
  const key = String(status || '').toUpperCase();
  const style = ORDER_STYLES[key] || 'bg-gray-50 text-gray-700 border-gray-200';
  const label = key.replace(/_/g, ' ');

  return (
    <span
      className={`inline-flex items-center rounded-full border px-2.5 py-0.5 text-xs font-semibold ${style} ${className}`}
    >
      {label}
    </span>
  );
}
