const PRODUCT_STATUS_CLASSES = {
  ACTIVE: 'bg-emerald-50 text-emerald-700 border-emerald-200',
  APPROVED: 'bg-teal-50 text-teal-700 border-teal-200',
  PENDING_APPROVAL: 'bg-amber-50 text-amber-800 border-amber-200',
  DRAFT: 'bg-gray-100 text-gray-700 border-gray-200',
  REJECTED: 'bg-red-50 text-red-700 border-red-200',
  OUT_OF_STOCK: 'bg-orange-50 text-orange-800 border-orange-200',
  INACTIVE: 'bg-slate-100 text-slate-700 border-slate-200',
  ARCHIVED: 'bg-zinc-100 text-zinc-600 border-zinc-300',
};

const BATCH_STATUS_CLASSES = {
  AVAILABLE: 'bg-emerald-50 text-emerald-700 border-emerald-200',
  LOW_STOCK: 'bg-amber-50 text-amber-800 border-amber-200',
  DEPLETED: 'bg-gray-100 text-gray-600 border-gray-200',
  EXPIRED: 'bg-red-50 text-red-700 border-red-200',
  DAMAGED: 'bg-orange-50 text-orange-800 border-orange-200',
  QUARANTINED: 'bg-purple-50 text-purple-800 border-purple-200',
  REJECTED: 'bg-red-50 text-red-700 border-red-200',
  INACTIVE: 'bg-slate-100 text-slate-600 border-slate-200',
};

export function ProductStatusBadge({ status }) {
  const cls = PRODUCT_STATUS_CLASSES[status] || PRODUCT_STATUS_CLASSES.DRAFT;
  return (
    <span className={`inline-flex items-center rounded-full border px-2.5 py-0.5 text-xs font-semibold ${cls}`}>
      {String(status || '').replace(/_/g, ' ')}
    </span>
  );
}

export function BatchStatusBadge({ status }) {
  const cls = BATCH_STATUS_CLASSES[status] || BATCH_STATUS_CLASSES.AVAILABLE;
  return (
    <span className={`inline-flex items-center rounded-full border px-2.5 py-0.5 text-xs font-semibold ${cls}`}>
      {String(status || '').replace(/_/g, ' ')}
    </span>
  );
}

export function StockLevelBadge({ sellableStock, lowStock, outOfStock }) {
  if (outOfStock || Number(sellableStock) <= 0) {
    return (
      <span className="inline-flex items-center rounded-full border border-red-200 bg-red-50 px-2.5 py-0.5 text-xs font-semibold text-red-700">
        Out of Stock
      </span>
    );
  }
  if (lowStock) {
    return (
      <span className="inline-flex items-center rounded-full border border-amber-200 bg-amber-50 px-2.5 py-0.5 text-xs font-semibold text-amber-800">
        Low Stock
      </span>
    );
  }
  return (
    <span className="inline-flex items-center rounded-full border border-emerald-200 bg-emerald-50 px-2.5 py-0.5 text-xs font-semibold text-emerald-700">
      In Stock
    </span>
  );
}
