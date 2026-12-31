import { useEffect, useState } from 'react';
import { Receipt } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { getNavConfigForRoles } from '../../components/dashboard/dashboardNavConfig';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import EmptyState from '../../components/common/EmptyState';
import { useAuth } from '../../hooks/useAuth';
import { erpService } from '../../services/erpService';
import { ROUTES } from '../../constants/routes';
import { formatCurrency } from '../../utils/currencyFormatter';

export default function SupplierLedger() {
  const { roles, permissions } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles, permissions);

  const [ledger, setLedger] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    erpService
      .getSupplierLedger()
      .then((res) => setLedger(res))
      .catch((err) => setError(err?.message || 'Unable to load supplier ledger.'))
      .finally(() => setLoading(false));
  }, []);

  return (
    <DashboardLayout
      title="My Supplier Account Ledger"
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'Supplier', to: ROUTES.SUPPLIER_DASHBOARD }, { label: 'Ledger' }]}
      navItems={navItems}
    >
      {loading ? (
        <LoadingSpinner label="Loading supplier ledger..." />
      ) : error ? (
        <ErrorMessage message={error} />
      ) : ledger ? (
        <div className="space-y-6">
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-4">
            <div className="rounded-2xl border border-gray-200 bg-white p-4">
              <p className="text-xs font-semibold uppercase text-muted">Total Payable Recognized</p>
              <p className="mt-1 font-display text-2xl font-bold text-dark">{formatCurrency(ledger.totalPayables)}</p>
            </div>
            <div className="rounded-2xl border border-gray-200 bg-white p-4">
              <p className="text-xs font-semibold uppercase text-muted">Payments Received</p>
              <p className="mt-1 font-display text-2xl font-bold text-primary">{formatCurrency(ledger.totalPayments)}</p>
            </div>
            <div className="rounded-2xl border border-gray-200 bg-white p-4">
              <p className="text-xs font-semibold uppercase text-muted">Adjustments / Returns</p>
              <p className="mt-1 font-display text-2xl font-bold text-dark">{formatCurrency(ledger.totalAdjustments)}</p>
            </div>
            <div className="rounded-2xl border border-amber-200 bg-amber-50 p-4">
              <p className="text-xs font-semibold uppercase text-amber-800">Outstanding Receivable</p>
              <p className="mt-1 font-display text-2xl font-bold text-accent">{formatCurrency(ledger.outstandingPayable)}</p>
            </div>
          </div>

          {(ledger.entries || []).length === 0 ? (
            <EmptyState icon={Receipt} title="No ledger transactions yet" description="Goods receipts and payouts appear here." />
          ) : (
            <div className="overflow-x-auto rounded-2xl border border-gray-200 bg-white shadow-xs">
              <table className="min-w-full divide-y divide-gray-200 text-sm">
                <thead className="bg-surface text-left text-xs font-semibold uppercase text-muted">
                  <tr>
                    <th className="px-4 py-3">Ref / Date</th>
                    <th className="px-4 py-3">Type</th>
                    <th className="px-4 py-3">PO / GRN</th>
                    <th className="px-4 py-3">Notes</th>
                    <th className="px-4 py-3 text-right">Payable (+)</th>
                    <th className="px-4 py-3 text-right">Paid (-)</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-gray-100">
                  {ledger.entries.map((e) => (
                    <tr key={e.id}>
                      <td className="px-4 py-3 text-xs">
                        <p className="font-mono font-bold text-primary">{e.entryReference}</p>
                        <p className="text-muted">{e.transactionDate}</p>
                      </td>
                      <td className="px-4 py-3 text-xs font-semibold">{e.entryType}</td>
                      <td className="px-4 py-3 text-xs text-muted">{e.poNumber || e.grnNumber || '—'}</td>
                      <td className="px-4 py-3 text-xs">{e.notes}</td>
                      <td className="px-4 py-3 text-right font-semibold">{formatCurrency(e.payableAmount)}</td>
                      <td className="px-4 py-3 text-right font-semibold text-primary">{formatCurrency(e.paymentAmount)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>
      ) : null}
    </DashboardLayout>
  );
}
