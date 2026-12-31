import { useCallback, useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { ArrowLeft, Banknote, CheckCircle2, Loader2 } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { getNavConfigForRoles } from '../../components/dashboard/dashboardNavConfig';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import OrderStatusBadge from '../../components/orders/OrderStatusBadge';
import { orderService } from '../../services/orderService';
import { useAuth } from '../../hooks/useAuth';
import { ROUTES } from '../../constants/routes';
import { formatCurrency, formatQuantity, formatUnitLabel } from '../../utils/currencyFormatter';

const ALLOWED_ADMIN_NEXT = {
  PLACED: ['CONFIRMED', 'CANCELLED', 'REJECTED'],
  PENDING: ['CONFIRMED', 'CANCELLED', 'REJECTED'],
  CONFIRMED: ['PACKED', 'READY_FOR_DISPATCH', 'DISPATCHED', 'CANCELLED', 'REJECTED'],
  PROCESSING: ['PACKED', 'READY_FOR_DISPATCH', 'DISPATCHED', 'CANCELLED', 'REJECTED'],
  PACKED: ['READY_FOR_DISPATCH', 'DISPATCHED', 'CANCELLED'],
  READY_FOR_DISPATCH: ['DISPATCHED', 'CANCELLED'],
  OUT_FOR_DELIVERY: ['DELIVERED'],
  DISPATCHED: ['DELIVERED'],
};

export default function AdminOrderDetails() {
  const { id } = useParams();
  const { roles, permissions } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles, permissions);

  const [order, setOrder] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [targetStatus, setTargetStatus] = useState('');
  const [remarks, setRemarks] = useState('');
  const [paymentRemarks, setPaymentRemarks] = useState('');
  const [priority, setPriority] = useState('NORMAL');
  const [internalNotes, setInternalNotes] = useState('');
  const [issueFlag, setIssueFlag] = useState(false);
  const [issueSummary, setIssueSummary] = useState('');
  const [amendmentNotes, setAmendmentNotes] = useState('');
  const [saving, setSaving] = useState(false);
  const [feedback, setFeedback] = useState('');

  const loadOrder = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = await orderService.getOrderDetailsAdmin(id);
      setOrder(data);
      setPriority(data.priority || 'NORMAL');
      setInternalNotes(data.internalNotes || '');
      setIssueFlag(Boolean(data.issueFlag));
      setIssueSummary(data.issueSummary || '');
      setAmendmentNotes(data.amendmentNotes || '');
      const nextList = ALLOWED_ADMIN_NEXT[data.orderStatus] || [];
      setTargetStatus(nextList[0] || '');
    } catch (err) {
      setError(err?.message || 'Unable to load order details.');
    } finally {
      setLoading(false);
    }
  }, [id]);

  useEffect(() => {
    loadOrder();
  }, [loadOrder]);

  const handleStatusUpdate = async (e) => {
    e.preventDefault();
    if (!targetStatus) return;
    setSaving(true);
    setFeedback('');
    try {
      const updated = await orderService.updateOrderStatusAdmin(id, {
        targetStatus,
        remarks: remarks.trim() || null,
      });
      setOrder(updated);
      setRemarks('');
      const nextList = ALLOWED_ADMIN_NEXT[updated.orderStatus] || [];
      setTargetStatus(nextList[0] || '');
      setFeedback(`Order status transitioned to ${updated.orderStatus}.`);
    } catch (err) {
      setFeedback(err?.message || 'Unable to update order status.');
    } finally {
      setSaving(false);
    }
  };

  const handleCodCollected = async (nextPaymentStatus) => {
    setSaving(true);
    setFeedback('');
    try {
      const updated = await orderService.updateCodPaymentStatusAdmin(id, {
        paymentStatus: nextPaymentStatus,
        remarks: paymentRemarks.trim() || 'Recorded via Admin Order Console',
      });
      setOrder(updated);
      setPaymentRemarks('');
      setFeedback(`COD payment status updated to ${updated.paymentStatus}.`);
    } catch (err) {
      setFeedback(err?.message || 'Unable to update payment status.');
    } finally {
      setSaving(false);
    }
  };

  const handleSaveMetadata = async (e) => {
    e.preventDefault();
    setSaving(true);
    setFeedback('');
    try {
      const updated = await orderService.updateOrderMetadataAdmin(id, {
        priority,
        internalNotes: internalNotes.trim() || null,
        issueFlag,
        issueSummary: issueSummary.trim() || null,
        amendmentNotes: amendmentNotes.trim() || null,
      });
      setOrder(updated);
      setFeedback('Operational priority, notes, and issue details updated.');
    } catch (err) {
      setFeedback(err?.message || 'Unable to save operational metadata.');
    } finally {
      setSaving(false);
    }
  };

  const allowedTransitions = order ? ALLOWED_ADMIN_NEXT[order.orderStatus] || [] : [];

  return (
    <DashboardLayout
      title={order ? `Admin Order ${order.orderNumber}` : 'Admin Order Details'}
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'Order Management', to: ROUTES.ADMIN_ORDERS }, { label: `#${id}` }]}
      navItems={navItems}
    >
      {loading ? (
        <LoadingSpinner label="Loading order workspace..." />
      ) : error ? (
        <ErrorMessage message={error} onRetry={loadOrder} />
      ) : order ? (
        <div className="space-y-6">
          <div className="flex flex-wrap items-center justify-between gap-4 rounded-2xl border border-gray-200 bg-white p-6 shadow-xs">
            <div>
              <Link to={ROUTES.ADMIN_ORDERS} className="inline-flex items-center gap-1 text-xs font-semibold text-primary hover:underline">
                <ArrowLeft className="h-3.5 w-3.5" />
                Back to Orders
              </Link>
              <div className="mt-2 flex flex-wrap items-center gap-2.5">
                <h2 className="font-display text-2xl font-bold text-dark">{order.orderNumber}</h2>
                <OrderStatusBadge status={order.orderStatus} />
                <OrderStatusBadge status={order.paymentStatus} />
              </div>
              <p className="mt-1 text-xs text-muted">
                Customer: <strong>{order.customerName}</strong> ({order.customerEmail}) · {order.customerBusinessName || 'Wholesale Buyer'}
              </p>
            </div>
            <div className="text-right">
              <p className="text-xs text-muted">Order Total (COD)</p>
              <p className="font-display text-2xl font-bold text-primary">{formatCurrency(order.totalAmount)}</p>
            </div>
          </div>

          {feedback && (
            <div className="rounded-xl bg-emerald-50 px-4 py-3 text-sm font-medium text-emerald-900">
              {feedback}
            </div>
          )}

          <div className="grid grid-cols-1 gap-6 lg:grid-cols-2">
            {/* Workflow Controls */}
            <form onSubmit={handleStatusUpdate} className="rounded-2xl border border-gray-200 bg-white p-5 shadow-xs space-y-4">
              <h3 className="font-display text-base font-bold text-dark">Transition Order Lifecycle</h3>
              {allowedTransitions.length === 0 ? (
                <p className="text-sm text-muted">Order is in terminal status <strong>{order.orderStatus}</strong>.</p>
              ) : (
                <>
                  <div>
                    <label className="block text-xs font-semibold text-dark">Next Status</label>
                    <select
                      value={targetStatus}
                      onChange={(e) => setTargetStatus(e.target.value)}
                      className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
                    >
                      {allowedTransitions.map((s) => (
                        <option key={s} value={s}>
                          {s.replace(/_/g, ' ')}
                        </option>
                      ))}
                    </select>
                  </div>
                  <div>
                    <label className="block text-xs font-semibold text-dark">Audit Remarks</label>
                    <textarea
                      rows={2}
                      value={remarks}
                      onChange={(e) => setRemarks(e.target.value)}
                      placeholder="Dispatch bay / verification note..."
                      className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
                    />
                  </div>
                  <button
                    type="submit"
                    disabled={saving}
                    className="inline-flex items-center gap-2 rounded-xl bg-primary px-4 py-2 text-sm font-semibold text-white hover:bg-primary-dark"
                  >
                    {saving && <Loader2 className="h-4 w-4 animate-spin" />}
                    Apply Status Update
                  </button>
                </>
              )}
            </form>

            {/* COD Collection Controls */}
            <div className="rounded-2xl border border-gray-200 bg-white p-5 shadow-xs space-y-4">
              <h3 className="font-display text-base font-bold text-dark">Cash on Delivery (COD) Settlement</h3>
              <p className="text-xs text-muted">
                Current payment status: <strong>{order.paymentStatus}</strong> · Method: {order.paymentMethod}
              </p>
              <input
                type="text"
                value={paymentRemarks}
                onChange={(e) => setPaymentRemarks(e.target.value)}
                placeholder="Receipt reference or cash settlement remark..."
                className="w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
              />
              <div className="flex flex-wrap gap-2">
                <button
                  type="button"
                  disabled={saving || order.paymentStatus === 'COLLECTED'}
                  onClick={() => handleCodCollected('COLLECTED')}
                  className="inline-flex items-center gap-1.5 rounded-xl bg-primary px-4 py-2 text-xs font-semibold text-white hover:bg-primary-dark disabled:opacity-50"
                >
                  <Banknote className="h-4 w-4" />
                  Mark COD Collected
                </button>
                <button
                  type="button"
                  disabled={saving || order.paymentStatus === 'PAID'}
                  onClick={() => handleCodCollected('PAID')}
                  className="inline-flex items-center gap-1.5 rounded-xl border border-emerald-200 bg-mint-bg px-4 py-2 text-xs font-semibold text-primary hover:bg-emerald-100 disabled:opacity-50"
                >
                  <CheckCircle2 className="h-4 w-4" />
                  Mark Paid
                </button>
              </div>
            </div>
          </div>

          {/* Phase 7 Operational Priority, Notes & Issue Controls */}
          <form onSubmit={handleSaveMetadata} className="rounded-2xl border border-gray-200 bg-white p-5 shadow-xs space-y-4">
            <h3 className="font-display text-base font-bold text-dark">Operational Priority, Internal Notes &amp; Issue Tracking</h3>
            <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
              <div>
                <label className="block text-xs font-semibold text-dark">Priority</label>
                <select
                  value={priority}
                  onChange={(e) => setPriority(e.target.value)}
                  className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
                >
                  <option value="NORMAL">NORMAL</option>
                  <option value="HIGH">HIGH</option>
                  <option value="URGENT">URGENT</option>
                </select>
              </div>
              <div className="flex items-end pb-2">
                <label className="inline-flex items-center gap-2 text-sm font-medium text-dark">
                  <input
                    type="checkbox"
                    checked={issueFlag}
                    onChange={(e) => setIssueFlag(e.target.checked)}
                    className="h-4 w-4 rounded border-gray-300 text-primary"
                  />
                  Flag Operational Issue
                </label>
              </div>
              <div>
                <label className="block text-xs font-semibold text-dark">Issue Summary</label>
                <input
                  type="text"
                  value={issueSummary}
                  onChange={(e) => setIssueSummary(e.target.value)}
                  placeholder="Shortage, truck delay, crate swap..."
                  className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
                />
              </div>
            </div>
            <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
              <div>
                <label className="block text-xs font-semibold text-dark">Internal Dispatch Notes</label>
                <textarea
                  rows={2}
                  value={internalNotes}
                  onChange={(e) => setInternalNotes(e.target.value)}
                  className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
                />
              </div>
              <div>
                <label className="block text-xs font-semibold text-dark">Controlled Amendment Log</label>
                <textarea
                  rows={2}
                  value={amendmentNotes}
                  onChange={(e) => setAmendmentNotes(e.target.value)}
                  className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
                />
              </div>
            </div>
            <button
              type="submit"
              disabled={saving}
              className="inline-flex items-center gap-2 rounded-xl border border-primary bg-mint-bg px-4 py-2 text-xs font-semibold text-primary hover:bg-emerald-100"
            >
              Save Operational Details
            </button>
          </form>

          {/* Supplier Fulfillments & Line Items */}
          <div className="rounded-2xl border border-gray-200 bg-white p-5 shadow-xs space-y-4">
            <h3 className="font-display text-base font-bold text-dark">Supplier Fulfillments &amp; Items</h3>
            {(order.fulfillments || []).map((f) => (
              <div key={f.id} className="rounded-xl border border-gray-200 p-4">
                <div className="flex flex-wrap items-center justify-between gap-2 border-b border-gray-100 pb-2">
                  <div>
                    <p className="font-bold text-dark">
                      {f.fulfillmentNumber} · {f.supplierName}
                    </p>
                    <p className="text-xs text-muted">Subtotal: {formatCurrency(f.subtotal)}</p>
                  </div>
                  <OrderStatusBadge status={f.fulfillmentStatus} />
                </div>
                <div className="mt-2 divide-y divide-gray-100">
                  {(f.items || []).map((item) => (
                    <div key={item.id} className="flex items-center justify-between py-2 text-xs">
                      <span>
                        <strong>{item.productNameSnapshot}</strong> ({formatQuantity(item.quantity, item.unit)}) ×{' '}
                        {formatCurrency(item.unitPrice)}/{formatUnitLabel(item.unit)}
                      </span>
                      <span className="font-bold">{formatCurrency(item.totalPrice)}</span>
                    </div>
                  ))}
                </div>
              </div>
            ))}
          </div>

          {/* Audit Timeline */}
          <div className="rounded-2xl border border-gray-200 bg-white p-5 shadow-xs">
            <h3 className="font-display text-base font-bold text-dark">Complete Audit History</h3>
            <ul className="mt-3 space-y-2 text-xs">
              {(order.timeline || []).map((h) => (
                <li key={h.id} className="rounded-lg bg-surface p-3">
                  <div className="flex flex-wrap justify-between gap-2 font-semibold text-dark">
                    <span>
                      {h.previousStatus || 'NEW'} → {h.newStatus} ({h.actorRole || 'SYSTEM'})
                    </span>
                    <span className="text-muted">{new Date(h.createdAt).toLocaleString()}</span>
                  </div>
                  <p className="mt-1 text-muted">{h.customerVisibleMessage || h.remarks}</p>
                </li>
              ))}
            </ul>
          </div>
        </div>
      ) : null}
    </DashboardLayout>
  );
}
