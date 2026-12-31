import { useCallback, useEffect, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { Receipt, RotateCcw } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { getNavConfigForRoles } from '../../components/dashboard/dashboardNavConfig';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import EmptyState from '../../components/common/EmptyState';
import Button from '../../components/common/Button';
import { useAuth } from '../../hooks/useAuth';
import { erpService } from '../../services/erpService';
import { formatCurrency } from '../../utils/currencyFormatter';

export default function CustomerLedger() {
  const [searchParams] = useSearchParams();
  const initialCustomerId = searchParams.get('customerId') || '';

  const { roles, permissions } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles, permissions);

  const [customers, setCustomers] = useState([]);
  const [selectedCustomerId, setSelectedCustomerId] = useState(initialCustomerId);
  const [ledger, setLedger] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [feedback, setFeedback] = useState('');

  const [adjType, setAdjType] = useState('ADJUSTMENT');
  const [adjAmount, setAdjAmount] = useState('');
  const [adjDesc, setAdjDesc] = useState('');

  const loadCustomers = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const crm = await erpService.listCrmCustomers({ size: 100 });
      const list = crm?.content || [];
      setCustomers(list);
      if (!selectedCustomerId && list[0]?.customerId) {
        setSelectedCustomerId(String(list[0].customerId));
      }
    } catch (err) {
      setError(err?.message || 'Unable to load customer accounts.');
    } finally {
      setLoading(false);
    }
  }, [selectedCustomerId]);

  const loadLedger = useCallback(async (custId) => {
    if (!custId) return;
    setError('');
    try {
      const data = await erpService.getAdminCustomerLedger(custId);
      setLedger(data);
    } catch (err) {
      setError(err?.message || 'Unable to load customer ledger.');
    }
  }, []);

  useEffect(() => {
    loadCustomers();
  }, [loadCustomers]);

  useEffect(() => {
    if (selectedCustomerId) loadLedger(selectedCustomerId);
  }, [selectedCustomerId, loadLedger]);

  const handlePostAdjustment = async (e) => {
    e.preventDefault();
    if (!selectedCustomerId) return;
    setError('');
    setFeedback('');
    try {
      await erpService.postCustomerAdjustment(selectedCustomerId, {
        entryType: adjType,
        amount: Number(adjAmount),
        description: adjDesc.trim(),
      });
      setAdjAmount('');
      setAdjDesc('');
      setFeedback('Customer ledger adjustment posted.');
      await loadLedger(selectedCustomerId);
    } catch (err) {
      setError(err?.message || 'Failed to post adjustment.');
    }
  };

  const handleReverseEntry = async (entryId) => {
    setError('');
    setFeedback('');
    try {
      await erpService.reverseCustomerLedgerEntry(entryId, 'Reversed via Admin Customer Ledger');
      setFeedback('Ledger entry reversed cleanly.');
      await loadLedger(selectedCustomerId);
    } catch (err) {
      setError(err?.message || 'Unable to reverse entry.');
    }
  };

  return (
    <DashboardLayout
      title="Customer Account Ledger"
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'Customers' }, { label: 'Customer Ledger' }]}
      navItems={navItems}
    >
      <div className="space-y-6">
        <div className="rounded-2xl border border-gray-200 bg-white p-4 shadow-xs">
          <label className="block text-xs font-semibold text-dark">Select Customer Account</label>
          <select
            value={selectedCustomerId}
            onChange={(e) => setSelectedCustomerId(e.target.value)}
            className="mt-1 w-full max-w-md rounded-xl border border-gray-200 px-3 py-2 text-sm"
          >
            <option value="">Choose customer...</option>
            {customers.map((c) => (
              <option key={c.customerId} value={c.customerId}>
                {c.businessName || c.fullName} ({c.email})
              </option>
            ))}
          </select>
        </div>

        {feedback && (
          <div className="rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm font-medium text-emerald-900">
            {feedback}
          </div>
        )}
        {error && <ErrorMessage message={error} />}

        {loading ? (
          <LoadingSpinner label="Loading customer ledger..." />
        ) : ledger ? (
          <>
            <div className="grid grid-cols-1 gap-4 sm:grid-cols-4">
              <div className="rounded-2xl border border-gray-200 bg-white p-4">
                <p className="text-xs font-semibold uppercase text-muted">Total Billed Debits</p>
                <p className="mt-1 font-display text-2xl font-bold text-dark">{formatCurrency(ledger.totalDebits)}</p>
              </div>
              <div className="rounded-2xl border border-gray-200 bg-white p-4">
                <p className="text-xs font-semibold uppercase text-muted">Total Credits / Payments</p>
                <p className="mt-1 font-display text-2xl font-bold text-primary">{formatCurrency(ledger.totalCredits)}</p>
              </div>
              <div className="rounded-2xl border border-amber-200 bg-amber-50 p-4">
                <p className="text-xs font-semibold uppercase text-amber-800">Outstanding Receivable</p>
                <p className="mt-1 font-display text-2xl font-bold text-accent">{formatCurrency(ledger.outstandingBalance)}</p>
              </div>
              <div className="rounded-2xl border border-emerald-200 bg-mint-bg p-4">
                <p className="text-xs font-semibold uppercase text-primary">Available Credit</p>
                <p className="mt-1 font-display text-2xl font-bold text-primary">
                  {formatCurrency(ledger.creditAccount?.availableCredit ?? 0)}
                </p>
              </div>
            </div>

            <form onSubmit={handlePostAdjustment} className="grid grid-cols-1 gap-3 rounded-2xl border border-gray-200 bg-white p-4 shadow-xs sm:grid-cols-4">
              <select
                value={adjType}
                onChange={(e) => setAdjType(e.target.value)}
                className="rounded-xl border border-gray-200 px-3 py-2 text-sm"
              >
                <option value="ADJUSTMENT">Manual Debit Adjustment</option>
                <option value="CREDIT_NOTE">Customer Credit Note</option>
                <option value="OPENING_BALANCE">Opening Balance</option>
              </select>
              <input
                type="number"
                step="0.01"
                min="0.01"
                required
                placeholder="Amount (Rs.)"
                value={adjAmount}
                onChange={(e) => setAdjAmount(e.target.value)}
                className="rounded-xl border border-gray-200 px-3 py-2 text-sm"
              />
              <input
                type="text"
                required
                placeholder="Audit description..."
                value={adjDesc}
                onChange={(e) => setAdjDesc(e.target.value)}
                className="rounded-xl border border-gray-200 px-3 py-2 text-sm"
              />
              <Button type="submit" size="sm">Post Ledger Entry</Button>
            </form>

            {(ledger.entries || []).length === 0 ? (
              <EmptyState icon={Receipt} title="No ledger transactions" description="Delivered orders, returns, and recorded payments appear here automatically." />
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
                      <th className="px-4 py-3 text-right">Action</th>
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
                        <td className="px-4 py-3 text-xs text-dark">{entry.description}</td>
                        <td className="px-4 py-3 text-right font-semibold">{formatCurrency(entry.debitAmount)}</td>
                        <td className="px-4 py-3 text-right font-semibold text-primary">{formatCurrency(entry.creditAmount)}</td>
                        <td className="px-4 py-3 text-right">
                          {entry.entryType !== 'REVERSAL' && (
                            <button
                              type="button"
                              onClick={() => handleReverseEntry(entry.id)}
                              className="inline-flex items-center gap-1 rounded-lg border border-red-200 px-2 py-1 text-xs font-semibold text-danger hover:bg-red-50"
                            >
                              <RotateCcw className="h-3 w-3" /> Reverse
                            </button>
                          )}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </>
        ) : null}
      </div>
    </DashboardLayout>
  );
}
