import { useCallback, useEffect, useState } from 'react';
import { CreditCard, IndianRupee, RefreshCw, Search, ShieldCheck } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import StatCard from '../../components/dashboard/StatCard';
import { ADMIN_NAV } from '../../components/dashboard/dashboardNavConfig';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import Pagination from '../../components/common/Pagination';
import OrderStatusBadge from '../../components/orders/OrderStatusBadge';
import { paymentGatewayService } from '../../services/paymentGatewayService';
import { ROUTES } from '../../constants/routes';
import { formatCurrency } from '../../utils/currencyFormatter';

export default function GatewayPaymentsManagement() {
  const [summary, setSummary] = useState(null);
  const [payments, setPayments] = useState([]);
  const [statusFilter, setStatusFilter] = useState('');
  const [search, setSearch] = useState('');
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [feedback, setFeedback] = useState('');

  const loadData = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const [sum, list] = await Promise.all([
        paymentGatewayService.getAdminPaymentSummary(),
        paymentGatewayService.getAdminGatewayPayments({
          status: statusFilter || undefined,
          search: search.trim() || undefined,
          page,
          size: 20,
        }),
      ]);
      setSummary(sum);
      setPayments(list?.content || []);
      setTotalPages(list?.totalPages || 0);
    } catch (err) {
      setError(err?.message || 'Unable to load online gateway payments.');
    } finally {
      setLoading(false);
    }
  }, [page, statusFilter, search]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const handleReconcile = async (paymentId) => {
    setFeedback('');
    setError('');
    try {
      const rec = await paymentGatewayService.reconcilePayment(paymentId);
      setFeedback(`Reconciliation completed (${rec.reconciliationStatus}): ${rec.notes}`);
      loadData();
    } catch (err) {
      setError(err?.message || 'Reconciliation failed.');
    }
  };

  return (
    <DashboardLayout
      title="Online Payments & Gateway"
      roleLabel="Administrator"
      breadcrumbs={[{ label: 'Admin', to: ROUTES.ADMIN_DASHBOARD }, { label: 'Online Payments' }]}
      navItems={ADMIN_NAV}
    >
      <div className="space-y-6">
        {summary && (
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
            <StatCard
              title="Today's Online Captured"
              value={formatCurrency(summary.todaysOnlinePayments)}
              subtitle={`Gateway: ${summary.gatewayEnabled ? summary.gatewayMode.toUpperCase() : 'DISABLED'}`}
              icon={CreditCard}
            />
            <StatCard
              title="Total Captured"
              value={formatCurrency(summary.totalCapturedAmount)}
              subtitle={`Gateway Fees: ${formatCurrency(summary.totalGatewayFees)}`}
              icon={IndianRupee}
            />
            <StatCard
              title="Pending / Failed"
              value={`${summary.pendingPaymentsCount} / ${summary.failedPaymentsCount}`}
              subtitle="Awaiting completion or retry"
              icon={RefreshCw}
              tone="amber"
            />
            <StatCard
              title="Recon Issues / Invoices"
              value={`${summary.reconciliationIssuesCount} / ${summary.generatedInvoicesCount}`}
              subtitle="Mismatches vs issued documents"
              icon={ShieldCheck}
            />
          </div>
        )}

        <div className="flex flex-wrap items-center gap-3 rounded-2xl border border-gray-200 bg-white p-4">
          <div className="relative flex-1 min-w-[200px]">
            <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-muted" />
            <input
              type="search"
              value={search}
              onChange={(e) => {
                setSearch(e.target.value);
                setPage(0);
              }}
              placeholder="Search order #, Razorpay order ID, or txn ID..."
              className="w-full rounded-xl border border-gray-200 py-2 pl-9 pr-3 text-sm"
            />
          </div>
          <select
            value={statusFilter}
            onChange={(e) => {
              setStatusFilter(e.target.value);
              setPage(0);
            }}
            className="rounded-xl border border-gray-200 px-3 py-2 text-sm"
          >
            <option value="">All Statuses</option>
            <option value="CREATED">Created</option>
            <option value="CAPTURED">Captured</option>
            <option value="PAID">Paid</option>
            <option value="FAILED">Failed</option>
            <option value="PENDING">Pending</option>
            <option value="PARTIALLY_REFUNDED">Partially Refunded</option>
            <option value="REFUNDED">Refunded</option>
          </select>
        </div>

        {feedback && <div className="rounded-xl border border-emerald-200 bg-mint-bg p-3 text-sm text-primary">{feedback}</div>}
        {error && <ErrorMessage message={error} onRetry={loadData} />}

        {loading ? (
          <LoadingSpinner label="Loading gateway payments..." />
        ) : (
          <div className="space-y-4">
            <div className="overflow-x-auto rounded-2xl border border-gray-200 bg-white shadow-xs">
              <table className="min-w-full divide-y divide-gray-200 text-sm">
                <thead className="bg-surface text-left text-xs font-semibold uppercase text-muted">
                  <tr>
                    <th className="px-4 py-3">Order / Buyer</th>
                    <th className="px-4 py-3">Provider / Method</th>
                    <th className="px-4 py-3">Gateway IDs</th>
                    <th className="px-4 py-3">Status</th>
                    <th className="px-4 py-3 text-right">Amount</th>
                    <th className="px-4 py-3 text-right">Action</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-gray-100">
                  {payments.map((p) => (
                    <tr key={p.id}>
                      <td className="px-4 py-3 text-xs">
                        <p className="font-bold text-primary">{p.orderNumber}</p>
                        <p className="text-muted">{p.customerName}</p>
                      </td>
                      <td className="px-4 py-3 text-xs">
                        <p className="font-semibold text-dark">{p.paymentProvider || 'MANUAL'}</p>
                        <p className="text-muted">{p.paymentMethod}</p>
                      </td>
                      <td className="px-4 py-3 font-mono text-[11px] text-muted">
                        <p>{p.providerOrderId || '—'}</p>
                        <p>{p.providerPaymentId || ''}</p>
                      </td>
                      <td className="px-4 py-3"><OrderStatusBadge status={p.paymentStatus} /></td>
                      <td className="px-4 py-3 text-right font-bold">{formatCurrency(p.capturedAmount || p.expectedAmount)}</td>
                      <td className="px-4 py-3 text-right">
                        <button
                          type="button"
                          onClick={() => handleReconcile(p.id)}
                          className="rounded-lg border border-emerald-200 bg-mint-bg px-2.5 py-1 text-xs font-semibold text-primary hover:bg-emerald-100"
                        >
                          Reconcile
                        </button>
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
