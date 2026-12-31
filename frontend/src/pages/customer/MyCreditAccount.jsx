import { useEffect, useState } from 'react';
import { CreditCard, Receipt } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { CUSTOMER_NAV } from '../../components/dashboard/dashboardNavConfig';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import EmptyState from '../../components/common/EmptyState';
import { erpService } from '../../services/erpService';
import { ROUTES } from '../../constants/routes';
import { formatCurrency } from '../../utils/currencyFormatter';

export default function MyCreditAccount() {
  const [credit, setCredit] = useState(null);
  const [ledger, setLedger] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    Promise.all([erpService.getMyCredit(), erpService.getMyLedger()])
      .then(([cRes, lRes]) => {
        setCredit(cRes);
        setLedger(lRes);
      })
      .catch((err) => setError(err?.message || 'Unable to load your credit and account ledger.'))
      .finally(() => setLoading(false));
  }, []);

  return (
    <DashboardLayout
      title="Wholesale Credit & Account Ledger"
      roleLabel="Wholesale Buyer"
      breadcrumbs={[{ label: 'Customer', to: ROUTES.CUSTOMER_DASHBOARD }, { label: 'My Credit' }]}
      navItems={CUSTOMER_NAV}
    >
      {loading ? (
        <LoadingSpinner label="Loading credit account..." />
      ) : error ? (
        <ErrorMessage message={error} />
      ) : (
        <div className="space-y-6">
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-4">
            <div className="rounded-2xl border border-gray-200 bg-white p-4">
              <p className="text-xs font-semibold uppercase text-muted">Credit Status</p>
              <p className="mt-1 font-display text-xl font-bold text-primary">
                {credit?.creditEnabled ? `${credit.creditStatus} (${credit.creditPeriodDays}d)` : 'Not Enabled'}
              </p>
            </div>
            <div className="rounded-2xl border border-gray-200 bg-white p-4">
              <p className="text-xs font-semibold uppercase text-muted">Approved Limit</p>
              <p className="mt-1 font-display text-2xl font-bold text-dark">{formatCurrency(credit?.creditLimit)}</p>
            </div>
            <div className="rounded-2xl border border-amber-200 bg-amber-50 p-4">
              <p className="text-xs font-semibold uppercase text-amber-800">Outstanding Receivables</p>
              <p className="mt-1 font-display text-2xl font-bold text-accent">{formatCurrency(credit?.outstandingReceivables)}</p>
            </div>
            <div className="rounded-2xl border border-emerald-200 bg-mint-bg p-4">
              <p className="text-xs font-semibold uppercase text-primary">Available Credit</p>
              <p className="mt-1 font-display text-2xl font-bold text-primary">{formatCurrency(credit?.availableCredit)}</p>
            </div>
          </div>

          {!credit?.creditEnabled && (
            <div className="flex items-center gap-3 rounded-2xl border border-gray-200 bg-white p-4 text-xs text-muted">
              <CreditCard className="h-5 w-5 text-primary" />
              <span>Wholesale credit terms are disabled by default and require administrator approval based on trade verification.</span>
            </div>
          )}

          {(ledger?.entries || []).length === 0 ? (
            <EmptyState icon={Receipt} title="No ledger transactions yet" description="Credit bills, recorded payments, and return credits appear here." />
          ) : (
            <div className="overflow-x-auto rounded-2xl border border-gray-200 bg-white shadow-xs">
              <table className="min-w-full divide-y divide-gray-200 text-sm">
                <thead className="bg-surface text-left text-xs font-semibold uppercase text-muted">
                  <tr>
                    <th className="px-4 py-3">Ref / Date</th>
                    <th className="px-4 py-3">Type</th>
                    <th className="px-4 py-3">Order / Due</th>
                    <th className="px-4 py-3">Description</th>
                    <th className="px-4 py-3 text-right">Debit (+)</th>
                    <th className="px-4 py-3 text-right">Credit (-)</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-gray-100">
                  {ledger.entries.map((entry) => (
                    <tr key={entry.id}>
                      <td className="px-4 py-3 text-xs">
                        <p className="font-mono font-bold text-primary">{entry.entryReference}</p>
                        <p className="text-muted">{entry.transactionDate}</p>
                      </td>
                      <td className="px-4 py-3 text-xs font-semibold">{entry.entryType}</td>
                      <td className="px-4 py-3 text-xs text-muted">
                        {entry.orderNumber || '—'}
                        {entry.dueDate && <p>Due: {entry.dueDate}</p>}
                      </td>
                      <td className="px-4 py-3 text-xs">{entry.description}</td>
                      <td className="px-4 py-3 text-right font-semibold">{formatCurrency(entry.debitAmount)}</td>
                      <td className="px-4 py-3 text-right font-semibold text-primary">{formatCurrency(entry.creditAmount)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>
      )}
    </DashboardLayout>
  );
}
