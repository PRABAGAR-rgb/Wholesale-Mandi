import { useCallback, useEffect, useState } from 'react';
import { Award, FileText, Search, Sprout } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { getNavConfigForRoles } from '../../components/dashboard/dashboardNavConfig';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import EmptyState from '../../components/common/EmptyState';
import Pagination from '../../components/common/Pagination';
import Button from '../../components/common/Button';
import { useAuth } from '../../hooks/useAuth';
import { erpService } from '../../services/erpService';
import { ROUTES } from '../../constants/routes';
import { formatCurrency } from '../../utils/currencyFormatter';

export default function SupplierManagement() {
  const { roles, permissions } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles, permissions);

  const [suppliers, setSuppliers] = useState([]);
  const [search, setSearch] = useState('');
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [selectedPerf, setSelectedPerf] = useState(null);
  const [editing, setEditing] = useState(null);
  const [categoryInput, setCategoryInput] = useState('');
  const [notesInput, setNotesInput] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [feedback, setFeedback] = useState('');

  const loadSuppliers = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = await erpService.listCrmSuppliers({ search: search.trim() || undefined, page, size: 15 });
      setSuppliers(data?.content || []);
      setTotalPages(data?.totalPages || 0);
      setTotalElements(data?.totalElements || 0);
    } catch (err) {
      setError(err?.message || 'Unable to load supplier CRM list.');
    } finally {
      setLoading(false);
    }
  }, [search, page]);

  useEffect(() => {
    loadSuppliers();
  }, [loadSuppliers]);

  const handleSaveNotes = async (e) => {
    e.preventDefault();
    if (!editing) return;
    setError('');
    setFeedback('');
    try {
      await erpService.updateSupplierNotes(editing.supplierId, {
        supplierCategory: categoryInput.trim() || null,
        internalNotes: notesInput.trim() || null,
      });
      setFeedback(`Updated CRM profile for ${editing.supplierName}.`);
      setEditing(null);
      await loadSuppliers();
    } catch (err) {
      setError(err?.message || 'Failed to update supplier CRM notes.');
    }
  };

  const viewPerformance = async (supplierId) => {
    setError('');
    try {
      const perf = await erpService.getSupplierPerformance(supplierId);
      setSelectedPerf(perf);
    } catch (err) {
      setError(err?.message || 'Unable to calculate supplier performance.');
    }
  };

  return (
    <DashboardLayout
      title="Supplier Relationship Management (CRM)"
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'Suppliers' }, { label: 'Supplier Directory' }]}
      navItems={navItems}
    >
      <div className="space-y-6">
        <div className="flex flex-wrap items-center justify-between gap-3 rounded-2xl border border-gray-200 bg-white p-4 shadow-xs">
          <div className="relative min-w-[240px] flex-1">
            <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-muted" />
            <input
              type="search"
              value={search}
              onChange={(e) => {
                setSearch(e.target.value);
                setPage(0);
              }}
              placeholder="Search supplier name, farm, or category..."
              className="w-full rounded-xl border border-gray-200 py-2 pl-9 pr-3 text-sm"
            />
          </div>
          <Button to={ROUTES.ADMIN_SUPPLIER_LEDGER} variant="outline" size="sm">
            <FileText className="h-4 w-4" /> Supplier Payables Ledger
          </Button>
        </div>

        {feedback && (
          <div className="rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm font-medium text-emerald-900">
            {feedback}
          </div>
        )}
        {error && <ErrorMessage message={error} onRetry={loadSuppliers} />}

        {selectedPerf && (
          <div className="rounded-2xl border border-emerald-200 bg-mint-bg p-5 space-y-3">
            <div className="flex items-center justify-between">
              <h2 className="font-display text-base font-bold text-dark">
                Live Performance Scorecard: {selectedPerf.supplierName}
              </h2>
              <button
                type="button"
                onClick={() => setSelectedPerf(null)}
                className="text-xs font-semibold text-primary hover:underline"
              >
                Close
              </button>
            </div>
            <div className="grid grid-cols-2 gap-3 sm:grid-cols-5 text-xs">
              <div className="rounded-xl bg-white p-3">
                <p className="text-muted">Purchase Orders</p>
                <p className="text-lg font-bold text-dark">{selectedPerf.totalPurchaseOrders} ({selectedPerf.completedPurchaseOrders} completed)</p>
              </div>
              <div className="rounded-xl bg-white p-3">
                <p className="text-muted">On-Time Delivery</p>
                <p className="text-lg font-bold text-primary">{selectedPerf.onTimeDeliveryPercentage}%</p>
              </div>
              <div className="rounded-xl bg-white p-3">
                <p className="text-muted">Rejection Rate</p>
                <p className="text-lg font-bold text-danger">{selectedPerf.rejectionPercentage}%</p>
              </div>
              <div className="rounded-xl bg-white p-3">
                <p className="text-muted">Accepted Value</p>
                <p className="text-lg font-bold text-dark">{formatCurrency(selectedPerf.totalAcceptedPurchaseValue)}</p>
              </div>
              <div className="rounded-xl bg-white p-3">
                <p className="text-muted">Outstanding Payable</p>
                <p className="text-lg font-bold text-accent">{formatCurrency(selectedPerf.outstandingPayable)}</p>
              </div>
            </div>
          </div>
        )}

        {editing && (
          <form onSubmit={handleSaveNotes} className="rounded-2xl border border-gray-200 bg-white p-5 shadow-xs space-y-3">
            <h3 className="font-display text-base font-bold text-dark">
              Edit Supplier CRM Details — {editing.supplierName}
            </h3>
            <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
              <div>
                <label className="block text-xs font-semibold text-dark">Supplier Category</label>
                <input
                  type="text"
                  value={categoryInput}
                  onChange={(e) => setCategoryInput(e.target.value)}
                  placeholder="e.g., Leafy Greens Farm, Potato Mandi Co-op"
                  className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
                />
              </div>
              <div>
                <label className="block text-xs font-semibold text-dark">Internal Relationship Notes</label>
                <input
                  type="text"
                  value={notesInput}
                  onChange={(e) => setNotesInput(e.target.value)}
                  placeholder="Payment preferences, dispatch timings, grading notes..."
                  className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
                />
              </div>
            </div>
            <div className="flex gap-2">
              <Button type="submit" size="sm">Save CRM Notes</Button>
              <Button type="button" variant="ghost" size="sm" onClick={() => setEditing(null)}>Cancel</Button>
            </div>
          </form>
        )}

        {loading ? (
          <LoadingSpinner label="Loading supplier directory..." />
        ) : suppliers.length === 0 ? (
          <EmptyState icon={Sprout} title="No suppliers matched" description="Approved vegetable suppliers appear here with procurement metrics." />
        ) : (
          <div className="overflow-x-auto rounded-2xl border border-gray-200 bg-white shadow-xs">
            <table className="min-w-full divide-y divide-gray-200 text-sm">
              <thead className="bg-surface text-left text-xs font-semibold uppercase text-muted">
                <tr>
                  <th className="px-4 py-3">Supplier / Farm</th>
                  <th className="px-4 py-3">Category</th>
                  <th className="px-4 py-3 text-right">POs</th>
                  <th className="px-4 py-3 text-right">On-Time %</th>
                  <th className="px-4 py-3 text-right">Rejection %</th>
                  <th className="px-4 py-3 text-right">Accepted Value</th>
                  <th className="px-4 py-3 text-right">Payable</th>
                  <th className="px-4 py-3 text-right">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-gray-100">
                {suppliers.map((s) => (
                  <tr key={s.supplierId} className="hover:bg-mint-bg/30">
                    <td className="px-4 py-3">
                      <p className="font-semibold text-dark">{s.supplierName}</p>
                      <p className="text-xs text-muted">{s.farmName || s.email}</p>
                    </td>
                    <td className="px-4 py-3 text-xs">{s.supplierCategory || 'General Produce'}</td>
                    <td className="px-4 py-3 text-right">{s.totalPurchaseOrders}</td>
                    <td className="px-4 py-3 text-right font-semibold text-primary">{s.onTimeDeliveryPercentage}%</td>
                    <td className="px-4 py-3 text-right">{s.rejectionPercentage}%</td>
                    <td className="px-4 py-3 text-right">{formatCurrency(s.totalAcceptedPurchaseValue)}</td>
                    <td className="px-4 py-3 text-right font-bold text-dark">{formatCurrency(s.outstandingPayable)}</td>
                    <td className="px-4 py-3 text-right">
                      <div className="inline-flex gap-1.5">
                        <button
                          type="button"
                          onClick={() => viewPerformance(s.supplierId)}
                          className="inline-flex items-center gap-1 rounded-lg border border-gray-200 px-2.5 py-1 text-xs font-semibold text-dark hover:border-primary hover:text-primary"
                        >
                          <Award className="h-3.5 w-3.5" /> Metrics
                        </button>
                        <button
                          type="button"
                          onClick={() => {
                            setEditing(s);
                            setCategoryInput(s.supplierCategory || '');
                            setNotesInput(s.internalNotes || '');
                          }}
                          className="rounded-lg border border-primary px-2.5 py-1 text-xs font-semibold text-primary hover:bg-mint-bg"
                        >
                          Notes
                        </button>
                      </div>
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
