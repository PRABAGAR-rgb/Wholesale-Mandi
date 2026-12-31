import { useCallback, useEffect, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { CreditCard, ShieldCheck } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { getNavConfigForRoles } from '../../components/dashboard/dashboardNavConfig';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import Pagination from '../../components/common/Pagination';
import Button from '../../components/common/Button';
import { useAuth } from '../../hooks/useAuth';
import { erpService } from '../../services/erpService';
import { formatCurrency } from '../../utils/currencyFormatter';

export default function CreditManagement() {
  const [searchParams] = useSearchParams();
  const initialCustomerId = searchParams.get('customerId') || '';

  const { roles, permissions } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles, permissions);

  const [accounts, setAccounts] = useState([]);
  const [customers, setCustomers] = useState([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [feedback, setFeedback] = useState('');

  const [selectedCustomerId, setSelectedCustomerId] = useState(initialCustomerId);
  const [creditEnabled, setCreditEnabled] = useState(true);
  const [creditStatus, setCreditStatus] = useState('ACTIVE');
  const [creditLimit, setCreditLimit] = useState('50000');
  const [creditPeriodDays, setCreditPeriodDays] = useState('15');
  const [maxOverdueGraceDays, setMaxOverdueGraceDays] = useState('3');
  const [blockOnOverdue, setBlockOnOverdue] = useState(true);
  const [internalNotes, setInternalNotes] = useState('');

  const loadData = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const [accRes, crmRes] = await Promise.all([
        erpService.listCreditAccounts({ page, size: 15 }),
        erpService.listCrmCustomers({ size: 100 }),
      ]);
      setAccounts(accRes?.content || []);
      setTotalPages(accRes?.totalPages || 0);
      setTotalElements(accRes?.totalElements || 0);
      setCustomers(crmRes?.content || []);
    } catch (err) {
      setError(err?.message || 'Unable to load customer credit accounts.');
    } finally {
      setLoading(false);
    }
  }, [page]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const selectForEdit = (acc) => {
    setSelectedCustomerId(String(acc.customerId));
    setCreditEnabled(Boolean(acc.creditEnabled));
    setCreditStatus(acc.creditStatus || 'ACTIVE');
    setCreditLimit(String(acc.creditLimit ?? 0));
    setCreditPeriodDays(String(acc.creditPeriodDays ?? 15));
    setMaxOverdueGraceDays(String(acc.maxOverdueGraceDays ?? 3));
    setBlockOnOverdue(Boolean(acc.blockOnOverdue));
    setInternalNotes(acc.internalNotes || '');
  };

  const handleSave = async (e) => {
    e.preventDefault();
    if (!selectedCustomerId) {
      setError('Select a wholesale customer account first.');
      return;
    }
    setError('');
    setFeedback('');
    try {
      await erpService.configureCustomerCredit(selectedCustomerId, {
        creditEnabled,
        creditStatus,
        creditLimit: Number(creditLimit || 0),
        creditPeriodDays: Number(creditPeriodDays || 0),
        maxOverdueGraceDays: Number(maxOverdueGraceDays || 0),
        blockOnOverdue,
        internalNotes: internalNotes.trim() || null,
      });
      setFeedback('Customer wholesale credit facility updated successfully.');
      await loadData();
    } catch (err) {
      setError(err?.message || 'Unable to save customer credit policy.');
    }
  };

  return (
    <DashboardLayout
      title="Customer Credit Management"
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'Customers' }, { label: 'Credit Facility' }]}
      navItems={navItems}
    >
      <div className="space-y-6">
        {feedback && (
          <div className="rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm font-medium text-emerald-900">
            {feedback}
          </div>
        )}
        {error && <ErrorMessage message={error} onRetry={loadData} />}

        <form onSubmit={handleSave} className="rounded-2xl border border-gray-200 bg-white p-6 shadow-xs space-y-4">
          <div className="flex items-center gap-2">
            <ShieldCheck className="h-5 w-5 text-primary" />
            <h2 className="font-display text-lg font-bold text-dark">
              Approve / Update Customer Credit Facility
            </h2>
          </div>

          <div className="grid grid-cols-1 gap-4 sm:grid-cols-4">
            <div>
              <label className="block text-xs font-semibold text-dark">Customer *</label>
              <select
                value={selectedCustomerId}
                onChange={(e) => setSelectedCustomerId(e.target.value)}
                required
                className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
              >
                <option value="">Select customer...</option>
                {customers.map((c) => (
                  <option key={c.customerId} value={c.customerId}>
                    {c.businessName || c.fullName} ({c.email})
                  </option>
                ))}
              </select>
            </div>
            <div>
              <label className="block text-xs font-semibold text-dark">Credit Status</label>
              <select
                value={creditStatus}
                onChange={(e) => setCreditStatus(e.target.value)}
                className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
              >
                <option value="ACTIVE">ACTIVE</option>
                <option value="NOT_APPROVED">NOT_APPROVED</option>
                <option value="SUSPENDED">SUSPENDED</option>
                <option value="BLOCKED">BLOCKED</option>
              </select>
            </div>
            <div>
              <label className="block text-xs font-semibold text-dark">Credit Limit (Rs.)</label>
              <input
                type="number"
                min="0"
                step="0.01"
                value={creditLimit}
                onChange={(e) => setCreditLimit(e.target.value)}
                className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
              />
            </div>
            <div>
              <label className="block text-xs font-semibold text-dark">Credit Period (Days)</label>
              <input
                type="number"
                min="0"
                value={creditPeriodDays}
                onChange={(e) => setCreditPeriodDays(e.target.value)}
                className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
              />
            </div>
          </div>

          <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
            <div>
              <label className="block text-xs font-semibold text-dark">Overdue Grace Days</label>
              <input
                type="number"
                min="0"
                value={maxOverdueGraceDays}
                onChange={(e) => setMaxOverdueGraceDays(e.target.value)}
                className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
              />
            </div>
            <div className="flex items-end gap-4 pb-2">
              <label className="inline-flex items-center gap-2 text-xs font-semibold text-dark">
                <input
                  type="checkbox"
                  checked={creditEnabled}
                  onChange={(e) => setCreditEnabled(e.target.checked)}
                />
                Credit Enabled
              </label>
              <label className="inline-flex items-center gap-2 text-xs font-semibold text-dark">
                <input
                  type="checkbox"
                  checked={blockOnOverdue}
                  onChange={(e) => setBlockOnOverdue(e.target.checked)}
                />
                Block New Orders on Overdue
              </label>
            </div>
            <div>
              <label className="block text-xs font-semibold text-dark">Internal Credit Notes</label>
              <input
                type="text"
                value={internalNotes}
                onChange={(e) => setInternalNotes(e.target.value)}
                placeholder="Trade references, billing cycle agreement..."
                className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
              />
            </div>
          </div>

          <Button type="submit" size="sm">
            <CreditCard className="h-4 w-4" /> Save Credit Configuration
          </Button>
        </form>

        {loading ? (
          <LoadingSpinner label="Loading credit accounts..." />
        ) : (
          <div className="overflow-x-auto rounded-2xl border border-gray-200 bg-white shadow-xs">
            <table className="min-w-full divide-y divide-gray-200 text-sm">
              <thead className="bg-surface text-left text-xs font-semibold uppercase text-muted">
                <tr>
                  <th className="px-4 py-3">Customer / Business</th>
                  <th className="px-4 py-3">Status</th>
                  <th className="px-4 py-3 text-right">Limit</th>
                  <th className="px-4 py-3 text-right">Receivables</th>
                  <th className="px-4 py-3 text-right">Commitments</th>
                  <th className="px-4 py-3 text-right">Available Credit</th>
                  <th className="px-4 py-3 text-right">Overdue</th>
                  <th className="px-4 py-3 text-right">Action</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-gray-100">
                {accounts.map((acc) => (
                  <tr key={acc.id} className="hover:bg-mint-bg/30">
                    <td className="px-4 py-3">
                      <p className="font-semibold text-dark">{acc.businessName || acc.customerName}</p>
                      <p className="text-xs text-muted">{acc.customerEmail}</p>
                    </td>
                    <td className="px-4 py-3 text-xs">
                      <span className="rounded-full bg-mint-bg px-2.5 py-0.5 font-semibold text-primary">
                        {acc.creditStatus} ({acc.creditPeriodDays}d)
                      </span>
                    </td>
                    <td className="px-4 py-3 text-right font-semibold">{formatCurrency(acc.creditLimit)}</td>
                    <td className="px-4 py-3 text-right">{formatCurrency(acc.outstandingReceivables)}</td>
                    <td className="px-4 py-3 text-right text-muted">{formatCurrency(acc.pendingCreditCommitments)}</td>
                    <td className="px-4 py-3 text-right font-bold text-primary">{formatCurrency(acc.availableCredit)}</td>
                    <td className="px-4 py-3 text-right font-semibold text-danger">{formatCurrency(acc.overdueBalance)}</td>
                    <td className="px-4 py-3 text-right">
                      <button
                        type="button"
                        onClick={() => selectForEdit(acc)}
                        className="rounded-lg border border-primary px-2.5 py-1 text-xs font-semibold text-primary hover:bg-mint-bg"
                      >
                        Configure
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}

        <Pagination page={page} totalPages={totalPages} totalElements={totalElements} onPageChange={setPage} />
      </div>
    </DashboardLayout>
  );
}
