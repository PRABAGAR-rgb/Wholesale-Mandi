import { useCallback, useEffect, useState } from 'react';
import { Wallet } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { getNavConfigForRoles } from '../../components/dashboard/dashboardNavConfig';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import EmptyState from '../../components/common/EmptyState';
import Pagination from '../../components/common/Pagination';
import { useAuth } from '../../hooks/useAuth';
import { erpService } from '../../services/erpService';
import { ROUTES } from '../../constants/routes';
import { formatCurrency } from '../../utils/currencyFormatter';

export default function SupplierPayments() {
  const { roles, permissions } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles, permissions);

  const [payments, setPayments] = useState([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const loadData = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const res = await erpService.getSupplierPayments({ page, size: 15 });
      setPayments(res?.content || []);
      setTotalPages(res?.totalPages || 0);
      setTotalElements(res?.totalElements || 0);
    } catch (err) {
      setError(err?.message || 'Unable to load supplier settlements.');
    } finally {
      setLoading(false);
    }
  }, [page]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  return (
    <DashboardLayout
      title="My Settlement Payments"
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'Supplier', to: ROUTES.SUPPLIER_DASHBOARD }, { label: 'Payments' }]}
      navItems={navItems}
    >
      {error && <ErrorMessage message={error} onRetry={loadData} />}
      {loading ? (
        <LoadingSpinner label="Loading payment settlements..." />
      ) : payments.length === 0 ? (
        <EmptyState icon={Wallet} title="No supplier payouts yet" description="Confirmed cash, bank transfer, UPI, or cheque payouts appear here." />
      ) : (
        <div className="space-y-4">
          <div className="overflow-x-auto rounded-2xl border border-gray-200 bg-white shadow-xs">
            <table className="min-w-full divide-y divide-gray-200 text-sm">
              <thead className="bg-surface text-left text-xs font-semibold uppercase text-muted">
                <tr>
                  <th className="px-4 py-3">Payment Ref / Date</th>
                  <th className="px-4 py-3">Method</th>
                  <th className="px-4 py-3">External Ref</th>
                  <th className="px-4 py-3">Status</th>
                  <th className="px-4 py-3 text-right">Amount</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-gray-100">
                {payments.map((p) => (
                  <tr key={p.id}>
                    <td className="px-4 py-3 text-xs">
                      <p className="font-mono font-bold text-primary">{p.paymentReference}</p>
                      <p className="text-muted">{p.paymentDate}</p>
                    </td>
                    <td className="px-4 py-3 text-xs font-semibold">{p.paymentMethod}</td>
                    <td className="px-4 py-3 text-xs text-muted">{p.externalReference || '—'}</td>
                    <td className="px-4 py-3 text-xs">
                      <span className="rounded-full bg-mint-bg px-2.5 py-0.5 font-semibold text-primary">
                        {p.verificationStatus}
                      </span>
                    </td>
                    <td className="px-4 py-3 text-right font-bold">{formatCurrency(p.amount)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          <Pagination page={page} totalPages={totalPages} totalElements={totalElements} onPageChange={setPage} />
        </div>
      )}
    </DashboardLayout>
  );
}
