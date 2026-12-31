import { useCallback, useEffect, useState } from 'react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { ADMIN_NAV } from '../../components/dashboard/dashboardNavConfig';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import Pagination from '../../components/common/Pagination';
import OrderStatusBadge from '../../components/orders/OrderStatusBadge';
import { paymentGatewayService } from '../../services/paymentGatewayService';
import { ROUTES } from '../../constants/routes';
import { formatCurrency } from '../../utils/currencyFormatter';

export default function PaymentReconciliation() {
  const [logs, setLogs] = useState([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const loadLogs = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const res = await paymentGatewayService.getReconciliationLogs({ page, size: 20 });
      setLogs(res?.content || []);
      setTotalPages(res?.totalPages || 0);
    } catch (err) {
      setError(err?.message || 'Unable to load payment reconciliation logs.');
    } finally {
      setLoading(false);
    }
  }, [page]);

  useEffect(() => {
    loadLogs();
  }, [loadLogs]);

  return (
    <DashboardLayout
      title="Payment Reconciliation Audit"
      roleLabel="Administrator"
      breadcrumbs={[{ label: 'Admin', to: ROUTES.ADMIN_DASHBOARD }, { label: 'Reconciliation' }]}
      navItems={ADMIN_NAV}
    >
      {error && <ErrorMessage message={error} onRetry={loadLogs} />}
      {loading ? (
        <LoadingSpinner label="Loading reconciliation records..." />
      ) : (
        <div className="space-y-4">
          <div className="overflow-x-auto rounded-2xl border border-gray-200 bg-white shadow-xs">
            <table className="min-w-full divide-y divide-gray-200 text-sm">
              <thead className="bg-surface text-left text-xs font-semibold uppercase text-muted">
                <tr>
                  <th className="px-4 py-3">Order / Payment</th>
                  <th className="px-4 py-3">Internal vs Provider</th>
                  <th className="px-4 py-3">Status</th>
                  <th className="px-4 py-3">Issue / Notes</th>
                  <th className="px-4 py-3 text-right">Amount</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-gray-100">
                {logs.map((r) => (
                  <tr key={r.id}>
                    <td className="px-4 py-3 text-xs">
                      <p className="font-bold text-primary">{r.orderNumber}</p>
                      <p className="font-mono text-muted">{r.paymentReference || `#${r.paymentId}`}</p>
                    </td>
                    <td className="px-4 py-3 text-xs">
                      <span>{r.internalStatus}</span> vs <span className="font-semibold">{r.providerStatus || 'N/A'}</span>
                    </td>
                    <td className="px-4 py-3"><OrderStatusBadge status={r.reconciliationStatus} /></td>
                    <td className="px-4 py-3 text-xs text-muted">
                      {r.issueType && <span className="mr-1 font-semibold text-dark">[{r.issueType}]</span>}
                      {r.notes}
                    </td>
                    <td className="px-4 py-3 text-right font-bold">{formatCurrency(r.internalAmount)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          <Pagination page={page} totalPages={totalPages} onPageChange={setPage} />
        </div>
      )}
    </DashboardLayout>
  );
}
