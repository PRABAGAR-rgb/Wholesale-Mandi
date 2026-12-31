import { useCallback, useEffect, useState } from 'react';
import { Loader2, PlusCircle, RotateCcw } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { CUSTOMER_NAV } from '../../components/dashboard/dashboardNavConfig';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import EmptyState from '../../components/common/EmptyState';
import Pagination from '../../components/common/Pagination';
import OrderStatusBadge from '../../components/orders/OrderStatusBadge';
import { paymentGatewayService } from '../../services/paymentGatewayService';
import { orderService } from '../../services/orderService';
import { ROUTES } from '../../constants/routes';
import { formatCurrency } from '../../utils/currencyFormatter';

export default function RefundStatus() {
  const [refunds, setRefunds] = useState([]);
  const [paidOrders, setPaidOrders] = useState([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [feedback, setFeedback] = useState('');
  const [showForm, setShowForm] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [form, setForm] = useState({ orderId: '', amount: '', reason: '' });

  const loadData = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const [rfPage, ordPage] = await Promise.all([
        paymentGatewayService.getMyRefunds({ page, size: 15 }),
        orderService.getMyOrders({ page: 0, size: 50 }),
      ]);
      setRefunds(rfPage?.content || []);
      setTotalPages(rfPage?.totalPages || 0);
      setPaidOrders((ordPage?.content || []).filter((o) => ['PAID', 'CAPTURED', 'PARTIALLY_REFUNDED'].includes(o.paymentStatus)));
    } catch (err) {
      setError(err?.message || 'Unable to load refund history.');
    } finally {
      setLoading(false);
    }
  }, [page]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setFeedback('');
    setSubmitting(true);
    try {
      await paymentGatewayService.requestRefund({
        orderId: Number(form.orderId),
        amount: Number(form.amount),
        reason: form.reason.trim(),
        idempotencyKey: `rf-${Date.now()}`,
      });
      setFeedback('Refund request submitted for admin approval.');
      setShowForm(false);
      setForm({ orderId: '', amount: '', reason: '' });
      loadData();
    } catch (err) {
      setError(err?.message || 'Unable to submit refund request.');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <DashboardLayout
      title="My Refunds"
      roleLabel="Wholesale Buyer"
      breadcrumbs={[{ label: 'Customer', to: ROUTES.CUSTOMER_DASHBOARD }, { label: 'Refunds' }]}
      navItems={CUSTOMER_NAV}
    >
      <div className="space-y-5">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <p className="text-sm text-muted">Track partial and full refunds linked to paid wholesale orders or approved returns.</p>
          <button
            type="button"
            onClick={() => setShowForm((v) => !v)}
            className="inline-flex items-center gap-1.5 rounded-xl bg-primary px-4 py-2 text-xs font-semibold text-white hover:bg-primary-dark"
          >
            <PlusCircle className="h-4 w-4" />
            {showForm ? 'Cancel' : 'Request Refund'}
          </button>
        </div>

        {feedback && <div className="rounded-xl border border-emerald-200 bg-mint-bg p-3 text-sm text-primary">{feedback}</div>}
        {error && <ErrorMessage message={error} onRetry={loadData} />}

        {showForm && (
          <form onSubmit={handleSubmit} className="grid grid-cols-1 gap-4 rounded-2xl border border-emerald-200 bg-white p-5 sm:grid-cols-3">
            <div>
              <label className="block text-xs font-semibold text-dark">Paid Order *</label>
              <select
                required
                value={form.orderId}
                onChange={(e) => {
                  const chosen = paidOrders.find((o) => String(o.id) === e.target.value);
                  setForm({ ...form, orderId: e.target.value, amount: chosen ? String(chosen.totalAmount) : '' });
                }}
                className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
              >
                <option value="">Select paid order</option>
                {paidOrders.map((o) => (
                  <option key={o.id} value={o.id}>
                    {o.orderNumber} ({formatCurrency(o.totalAmount)})
                  </option>
                ))}
              </select>
            </div>
            <div>
              <label className="block text-xs font-semibold text-dark">Refund Amount (INR) *</label>
              <input
                type="number"
                step="0.01"
                min="0.01"
                required
                value={form.amount}
                onChange={(e) => setForm({ ...form, amount: e.target.value })}
                className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
              />
            </div>
            <div>
              <label className="block text-xs font-semibold text-dark">Reason *</label>
              <input
                type="text"
                required
                value={form.reason}
                onChange={(e) => setForm({ ...form, reason: e.target.value })}
                placeholder="Shortage, damage, cancellation..."
                className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
              />
            </div>
            <div className="sm:col-span-3 flex justify-end">
              <button
                type="submit"
                disabled={submitting}
                className="inline-flex items-center gap-2 rounded-xl bg-primary px-5 py-2 text-xs font-semibold text-white hover:bg-primary-dark"
              >
                {submitting && <Loader2 className="h-3.5 w-3.5 animate-spin" />}
                Submit Refund Request
              </button>
            </div>
          </form>
        )}

        {loading ? (
          <LoadingSpinner label="Loading refund requests..." />
        ) : refunds.length === 0 ? (
          <EmptyState icon={RotateCcw} title="No refund requests yet" description="Any online or manual refunds will appear here with live settlement status." />
        ) : (
          <div className="space-y-4">
            <div className="overflow-x-auto rounded-2xl border border-gray-200 bg-white shadow-xs">
              <table className="min-w-full divide-y divide-gray-200 text-sm">
                <thead className="bg-surface text-left text-xs font-semibold uppercase text-muted">
                  <tr>
                    <th className="px-4 py-3">Refund #</th>
                    <th className="px-4 py-3">Order</th>
                    <th className="px-4 py-3">Type</th>
                    <th className="px-4 py-3">Reason</th>
                    <th className="px-4 py-3">Status</th>
                    <th className="px-4 py-3 text-right">Amount</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-gray-100">
                  {refunds.map((rf) => (
                    <tr key={rf.id}>
                      <td className="px-4 py-3 font-semibold text-primary">{rf.refundNumber}</td>
                      <td className="px-4 py-3 text-dark">{rf.orderNumber}</td>
                      <td className="px-4 py-3 text-xs text-muted">{rf.refundType}</td>
                      <td className="px-4 py-3 text-xs text-muted">{rf.reason}</td>
                      <td className="px-4 py-3"><OrderStatusBadge status={rf.status} /></td>
                      <td className="px-4 py-3 text-right font-bold text-dark">{formatCurrency(rf.amount)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
            <Pagination page={page} totalPages={totalPages} onPageChange={setPage} />
          </div>
        )}
      </div>
    </DashboardLayout>
  );
}
