import { useCallback, useEffect, useState } from 'react';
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

export default function SupplierLedger() {
  const { roles, permissions } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles, permissions);

  const [suppliers, setSuppliers] = useState([]);
  const [selectedSupplierId, setSelectedSupplierId] = useState('');
  const [ledger, setLedger] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [feedback, setFeedback] = useState('');

  const [adjType, setAdjType] = useState('ADJUSTMENT');
  const [adjAmount, setAdjAmount] = useState('');
  const [adjNotes, setAdjNotes] = useState('');

  const loadSuppliers = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const crm = await erpService.listCrmSuppliers({ size: 100 });
      const list = crm?.content || [];
      setSuppliers(list);
      if (!selectedSupplierId && list[0]?.supplierId) {
        setSelectedSupplierId(String(list[0].supplierId));
      }
    } catch (err) {
      setError(err?.message || 'Unable to load suppliers.');
    } finally {
      setLoading(false);
    }
  }, [selectedSupplierId]);

  const loadLedger = useCallback(async (supId) => {
    if (!supId) return;
    setError('');
    try {
      const data = await erpService.getAdminSupplierLedger(supId);
      setLedger(data);
    } catch (err) {
      setError(err?.message || 'Unable to load supplier ledger.');
    }
  }, []);

  useEffect(() => {
    loadSuppliers();
  }, [loadSuppliers]);

  useEffect(() => {
    if (selectedSupplierId) loadLedger(selectedSupplierId);
  }, [selectedSupplierId, loadLedger]);

  const handlePostAdjustment = async (e) => {
    e.preventDefault();
    if (!selectedSupplierId) return;
    setError('');
    setFeedback('');
    try {
      await erpService.postSupplierAdjustment(selectedSupplierId, {
        entryType: adjType,
        amount: Number(adjAmount),
        notes: adjNotes.trim(),
      });
      setAdjAmount('');
      setAdjNotes('');
      setFeedback('Supplier ledger adjustment posted.');
      await loadLedger(selectedSupplierId);
    } catch (err) {
      setError(err?.message || 'Failed to post adjustment.');
    }
  };

  const handleReverseEntry = async (entryId) => {
    setError('');
    setFeedback('');
    try {
      await erpService.reverseSupplierLedgerEntry(entryId, 'Reversed via Admin Supplier Ledger');
      setFeedback('Ledger entry reversed via compensating audit entry.');
      await loadLedger(selectedSupplierId);
    } catch (err) {
      setError(err?.message || 'Unable to reverse entry.');
    }
  };

  return (
    <DashboardLayout
      title="Supplier Account Ledger"
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'Suppliers' }, { label: 'Supplier Ledger' }]}
      navItems={navItems}
    >
      <div className="space-y-6">
        <div className="flex flex-wrap items-center gap-4 rounded-2xl border border-gray-200 bg-white p-4 shadow-xs">
          <div className="min-w-[260px] flex-1">
            <label className="block text-xs font-semibold text-dark">Select Supplier Account</label>
            <select
              value={selectedSupplierId}
              onChange={(e) => setSelectedSupplierId(e.target.value)}
              className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
            >
              <option value="">Choose supplier...</option>
              {suppliers.map((s) => (
                <option key={s.supplierId} value={s.supplierId}>
                  {s.supplierName} ({s.email})
                </option>
              ))}
            </select>
          </div>
        </div>

        {feedback && (
          <div className="rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm font-medium text-emerald-900">
            {feedback}
          </div>
        )}
        {error && <ErrorMessage message={error} />}

        {loading ? (
          <LoadingSpinner label="Loading supplier ledger..." />
        ) : ledger ? (
          <>
            <div className="grid grid-cols-1 gap-4 sm:grid-cols-4">
              <div className="rounded-2xl border border-gray-200 bg-white p-4">
                <p className="text-xs font-semibold uppercase text-muted">Total Payables</p>
                <p className="mt-1 font-display text-2xl font-bold text-dark">{formatCurrency(ledger.totalPayables)}</p>
              </div>
              <div className="rounded-2xl border border-gray-200 bg-white p-4">
                <p className="text-xs font-semibold uppercase text-muted">Payments Settled</p>
                <p className="mt-1 font-display text-2xl font-bold text-primary">{formatCurrency(ledger.totalPayments)}</p>
              </div>
              <div className="rounded-2xl border border-gray-200 bg-white p-4">
                <p className="text-xs font-semibold uppercase text-muted">Adjustments / Returns</p>
                <p className="mt-1 font-display text-2xl font-bold text-dark">{formatCurrency(ledger.totalAdjustments)}</p>
              </div>
              <div className="rounded-2xl border border-amber-200 bg-amber-50 p-4">
                <p className="text-xs font-semibold uppercase text-amber-800">Outstanding Payable</p>
                <p className="mt-1 font-display text-2xl font-bold text-accent">{formatCurrency(ledger.outstandingPayable)}</p>
              </div>
            </div>

            <form onSubmit={handlePostAdjustment} className="grid grid-cols-1 gap-3 rounded-2xl border border-gray-200 bg-white p-4 shadow-xs sm:grid-cols-4">
              <select
                value={adjType}
                onChange={(e) => setAdjType(e.target.value)}
                className="rounded-xl border border-gray-200 px-3 py-2 text-sm"
              >
                <option value="ADJUSTMENT">Manual Adjustment</option>
                <option value="PURCHASE_BILL">Opening / Misc Payable Bill</option>
                <option value="SUPPLIER_CREDIT_NOTE">Supplier Credit Note</option>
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
                placeholder="Adjustment audit remark..."
                value={adjNotes}
                onChange={(e) => setAdjNotes(e.target.value)}
                className="rounded-xl border border-gray-200 px-3 py-2 text-sm"
              />
              <Button type="submit" size="sm">Post Ledger Entry</Button>
            </form>

            {(ledger.entries || []).length === 0 ? (
              <EmptyState icon={Receipt} title="No ledger entries yet" description="GRNs and supplier payments automatically create immutable ledger entries here." />
            ) : (
              <div className="overflow-x-auto rounded-2xl border border-gray-200 bg-white shadow-xs">
                <table className="min-w-full divide-y divide-gray-200 text-sm">
                  <thead className="bg-surface text-left text-xs font-semibold uppercase text-muted">
                    <tr>
                      <th className="px-4 py-3">Date / Ref</th>
                      <th className="px-4 py-3">Type</th>
                      <th className="px-4 py-3">PO / GRN</th>
                      <th className="px-4 py-3">Notes</th>
                      <th className="px-4 py-3 text-right">Payable (+)</th>
                      <th className="px-4 py-3 text-right">Payment (-)</th>
                      <th className="px-4 py-3 text-right">Adjustment</th>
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
                        <td className="px-4 py-3 text-xs text-muted">{entry.poNumber || entry.grnNumber || '—'}</td>
                        <td className="px-4 py-3 text-xs text-dark">{entry.notes}</td>
                        <td className="px-4 py-3 text-right font-semibold">{formatCurrency(entry.payableAmount)}</td>
                        <td className="px-4 py-3 text-right font-semibold text-primary">{formatCurrency(entry.paymentAmount)}</td>
                        <td className="px-4 py-3 text-right">{formatCurrency(entry.adjustmentAmount)}</td>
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
