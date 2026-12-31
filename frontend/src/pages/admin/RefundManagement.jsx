import { useCallback, useEffect, useState } from 'react';
import { Check, Play, X } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { ADMIN_NAV } from '../../components/dashboard/dashboardNavConfig';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import Pagination from '../../components/common/Pagination';
import OrderStatusBadge from '../../components/orders/OrderStatusBadge';
import { paymentGatewayService } from '../../services/paymentGatewayService';
import { ROUTES } from '../../constants/routes';
import { formatCurrency } from '../../utils/currencyFormatter';

export default function RefundManagement() {
  const [refunds, setRefunds] = useState([]);
  const [statusFilter, setStatusFilter] = useState('');
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [feedback, setFeedback] = useState('');

  const loadRefunds = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const res = await paymentGatewayService.getAdminRefunds({
        status: statusFilter || undefined,
        page,
        size: 20,
      });
      setRefunds(res?.content || []);
      setTotalPages(res?.totalPages || 0);
    } catch (err) {
      setError(err?.message || 'Unable to load refunds.');
    } finally {
      setLoading(false);
    }
  }, [page, statusFilter]);

  useEffect(() => {
    loadRefunds();
  }, [loadRefunds]);

  const handleAction = async (fn, successMsg) => {
    setError('');
    setFeedback('');
    try {
      await fn();
      setFeedback(successMsg);
      loadRefunds();
    } catch (err) {
      setError(err?.message || 'Action failed.');
    }
  };

  return (
    <DashboardLayout
      title="Refunds & Credit Reversals"
      roleLabel="Administrator"
      breadcrumbs={[{ label: 'Admin', to: ROUTES.ADMIN_DASHBOARD }, { label: 'Refunds' }]}
      navItems={ADMIN_NAV}
    >
      <div className="space-y-5">
        <div className="flex flex-wrap items-center justify-between gap-3 rounded-2xl border border-gray-200 bg-white p-4">
          <p className="text-sm text-muted">Approve, reject, or execute Razorpay &amp; manual refunds with automatic Credit Note issuance.</p>
          <select
            value={statusFilter}
            onChange={(e) => {
              setStatusFilter(e.target.value);
              setPage(0);
            }}
            className="rounded-xl border border-gray-200 px-3 py-2 text-sm"
          >
            <option value="">All Statuses</option>
            <option value="REQUESTED">Requested</option>
            <option value="APPROVED">Approved</option>
            <option value="PROCESSED">Processed</option>
            <option value="REJECTED">Rejected</option>
            <option value="FAILED">Failed</option>
          </select>
        </div>

        {feedback && <div className="rounded-xl border border-emerald-200 bg-mint-bg p-3 text-sm text-primary">{feedback}</div>}
        {error && <ErrorMessage message={error} onRetry={loadRefunds} />}

        {loading ? (
          <LoadingSpinner label="Loading refund queue..." />
        ) : (
          <div className="space-y-4">
            <div className="overflow-x-auto rounded-2xl border border-gray-200 bg-white shadow-xs">
              <table className="min-w-full divide-y divide-gray-200 text-sm">
                <thead className="bg-surface text-left text-xs font-semibold uppercase text-muted">
                  <tr>
                    <th className="px-4 py-3">Refund / Order</th>
                    <th className="px-4 py-3">Buyer</th>
                    <th className="px-4 py-3">Reason</th>
                    <th className="px-4 py-3">Status</th>
                    <th className="px-4 py-3 text-right">Amount</th>
                    <th className="px-4 py-3 text-right">Actions</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-gray-100">
                  {refunds.map((rf) => (
                    <tr key={rf.id}>
                      <td className="px-4 py-3 text-xs">
                        <p className="font-bold text-primary">{rf.refundNumber}</p>
                        <p className="text-muted">{rf.orderNumber} · {rf.refundType}</p>
                      </td>
                      <td className="px-4 py-3 text-xs font-semibold">{rf.customerName}</td>
                      <td className="px-4 py-3 text-xs text-muted">{rf.reason}</td>
                      <td className="px-4 py-3"><OrderStatusBadge status={rf.status} /></td>
                      <td className="px-4 py-3 text-right font-bold">{formatCurrency(rf.amount)}</td>
                      <td className="px-4 py-3 text-right">
                        <div className="inline-flex gap-1.5">
                          {rf.status === 'REQUESTED' && (
                            <>
                              <button
                                type="button"
                                onClick={() => handleAction(() => paymentGatewayService.approveRefund(rf.id), 'Refund approved.')}
                                className="inline-flex items-center gap-1 rounded-lg bg-emerald-600 px-2.5 py-1 text-xs font-semibold text-white"
                              >
                                <Check className="h-3 w-3" /> Approve
                              </button>
                              <button
                                type="button"
                                onClick={() => handleAction(() => paymentGatewayService.rejectRefund(rf.id, 'Rejected by Admin'), 'Refund rejected.')}
                                className="inline-flex items-center gap-1 rounded-lg bg-red-600 px-2.5 py-1 text-xs font-semibold text-white"
                              >
                                <X className="h-3 w-3" /> Reject
                              </button>
                            </>
                          )}
                          {(rf.status === 'APPROVED' || rf.status === 'FAILED') && (
                            <button
                              type="button"
                              onClick={() => handleAction(() => paymentGatewayService.processRefund(rf.id), 'Refund processed & Credit Note generated.')}
                              className="inline-flex items-center gap-1 rounded-lg bg-primary px-2.5 py-1 text-xs font-semibold text-white"
                            >
                              <Play className="h-3 w-3" /> Execute Refund
                            </button>
                          )}
                        </div>
                      </td>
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
