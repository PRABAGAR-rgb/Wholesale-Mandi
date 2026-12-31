import { useCallback, useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { ArrowLeft, Loader2 } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { SUPPLIER_NAV } from '../../components/dashboard/dashboardNavConfig';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import OrderStatusBadge from '../../components/orders/OrderStatusBadge';
import { orderService } from '../../services/orderService';
import { ROUTES } from '../../constants/routes';
import { formatCurrency, formatQuantity, formatUnitLabel } from '../../utils/currencyFormatter';

const ALLOWED_SUPPLIER_NEXT = {
  PLACED: ['CONFIRMED', 'REJECTED'],
  CONFIRMED: ['PACKED', 'READY_FOR_DISPATCH', 'DISPATCHED', 'REJECTED'],
  PACKED: ['READY_FOR_DISPATCH', 'DISPATCHED'],
  READY_FOR_DISPATCH: ['DISPATCHED'],
};

export default function SupplierOrderDetails() {
  const { fulfillmentId } = useParams();
  const [fulfillment, setFulfillment] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [targetStatus, setTargetStatus] = useState('');
  const [remarks, setRemarks] = useState('');
  const [saving, setSaving] = useState(false);
  const [feedback, setFeedback] = useState('');

  const loadDetails = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = await orderService.getSupplierOrderDetails(fulfillmentId);
      setFulfillment(data);
      const next = ALLOWED_SUPPLIER_NEXT[data.fulfillmentStatus] || [];
      setTargetStatus(next[0] || '');
    } catch (err) {
      setError(err?.message || 'Unable to load supplier fulfillment.');
    } finally {
      setLoading(false);
    }
  }, [fulfillmentId]);

  useEffect(() => {
    loadDetails();
  }, [loadDetails]);

  const handleUpdate = async (e) => {
    e.preventDefault();
    if (!targetStatus) return;
    setSaving(true);
    setFeedback('');
    try {
      const updated = await orderService.updateSupplierOrderStatus(fulfillmentId, {
        targetStatus,
        remarks: remarks.trim() || null,
      });
      setFulfillment(updated);
      setRemarks('');
      const next = ALLOWED_SUPPLIER_NEXT[updated.fulfillmentStatus] || [];
      setTargetStatus(next[0] || '');
      setFeedback(`Fulfillment status updated to ${updated.fulfillmentStatus}.`);
    } catch (err) {
      setFeedback(err?.message || 'Unable to update fulfillment.');
    } finally {
      setSaving(false);
    }
  };

  const allowed = fulfillment ? ALLOWED_SUPPLIER_NEXT[fulfillment.fulfillmentStatus] || [] : [];

  return (
    <DashboardLayout
      title={fulfillment ? `Fulfillment ${fulfillment.fulfillmentNumber}` : 'Fulfillment Details'}
      roleLabel="Supplier"
      breadcrumbs={[{ label: 'Supplier Orders', to: ROUTES.SUPPLIER_ORDERS }, { label: `#${fulfillmentId}` }]}
      navItems={SUPPLIER_NAV}
    >
      {loading ? (
        <LoadingSpinner label="Loading fulfillment details..." />
      ) : error ? (
        <ErrorMessage message={error} onRetry={loadDetails} />
      ) : fulfillment ? (
        <div className="space-y-6">
          <div className="flex flex-wrap items-center justify-between gap-4 rounded-2xl border border-gray-200 bg-white p-6 shadow-xs">
            <div>
              <Link to={ROUTES.SUPPLIER_ORDERS} className="inline-flex items-center gap-1 text-xs font-semibold text-primary hover:underline">
                <ArrowLeft className="h-3.5 w-3.5" />
                Back to Supplier Orders
              </Link>
              <div className="mt-2 flex flex-wrap items-center gap-2.5">
                <h2 className="font-display text-2xl font-bold text-dark">{fulfillment.fulfillmentNumber}</h2>
                <OrderStatusBadge status={fulfillment.fulfillmentStatus} />
              </div>
              <p className="mt-1 text-xs text-muted">
                Parent Order: <strong>{fulfillment.orderNumber}</strong> · Buyer: {fulfillment.customerName}
              </p>
            </div>
            <div className="text-right">
              <p className="text-xs text-muted">Fulfillment Subtotal</p>
              <p className="font-display text-2xl font-bold text-primary">{formatCurrency(fulfillment.subtotal)}</p>
            </div>
          </div>

          {feedback && (
            <div className="rounded-xl bg-emerald-50 px-4 py-3 text-sm font-medium text-emerald-900">
              {feedback}
            </div>
          )}

          {allowed.length > 0 && (
            <form onSubmit={handleUpdate} className="rounded-2xl border border-gray-200 bg-white p-5 shadow-xs space-y-4">
              <h3 className="font-display text-base font-bold text-dark">Process Fulfillment Stage</h3>
              <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
                <select
                  value={targetStatus}
                  onChange={(e) => setTargetStatus(e.target.value)}
                  className="rounded-xl border border-gray-200 px-3 py-2 text-sm"
                >
                  {allowed.map((s) => (
                    <option key={s} value={s}>
                      {s.replace(/_/g, ' ')}
                    </option>
                  ))}
                </select>
                <input
                  type="text"
                  value={remarks}
                  onChange={(e) => setRemarks(e.target.value)}
                  placeholder="Crate count or dispatch note..."
                  className="rounded-xl border border-gray-200 px-3 py-2 text-sm"
                />
              </div>
              <button
                type="submit"
                disabled={saving}
                className="inline-flex items-center gap-2 rounded-xl bg-primary px-5 py-2 text-sm font-semibold text-white hover:bg-primary-dark"
              >
                {saving && <Loader2 className="h-4 w-4 animate-spin" />}
                Update Fulfillment Status
              </button>
            </form>
          )}

          <div className="rounded-2xl border border-gray-200 bg-white p-5 shadow-xs">
            <h3 className="font-display text-base font-bold text-dark">Assigned Wholesale Produce</h3>
            <div className="mt-3 divide-y divide-gray-100">
              {(fulfillment.items || []).map((item) => (
                <div key={item.id} className="flex items-center justify-between py-3 text-sm">
                  <div>
                    <p className="font-semibold text-dark">{item.productNameSnapshot}</p>
                    <p className="text-xs text-muted">
                      SKU: {item.skuSnapshot} · {formatQuantity(item.quantity, item.unit)} × {formatCurrency(item.unitPrice)}/{formatUnitLabel(item.unit)}
                    </p>
                  </div>
                  <p className="font-bold text-dark">{formatCurrency(item.totalPrice)}</p>
                </div>
              ))}
            </div>
          </div>
        </div>
      ) : null}
    </DashboardLayout>
  );
}
