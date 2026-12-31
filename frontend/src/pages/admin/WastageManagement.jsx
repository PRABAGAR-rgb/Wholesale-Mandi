import { useCallback, useEffect, useState } from 'react';
import { Download, RefreshCw, Trash2 } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { getNavConfigForRoles } from '../../components/dashboard/dashboardNavConfig';
import Button from '../../components/common/Button';
import EmptyState from '../../components/common/EmptyState';
import ErrorMessage from '../../components/common/ErrorMessage';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import Pagination from '../../components/common/Pagination';
import { WASTAGE_REASON_OPTIONS } from '../../constants/inventoryOptions';
import { useAuth } from '../../hooks/useAuth';
import { inventoryService } from '../../services/inventoryService';
import { reportService } from '../../services/reportService';
import { formatCurrency, formatQuantity } from '../../utils/currencyFormatter';

export default function WastageManagement() {
  const { roles, permissions } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles, permissions);
  const canManageWastage = permissions.includes('PERM_MANAGE_WASTAGE') || permissions.includes('MANAGE_WASTAGE') || roles.includes('SUPER_ADMIN');

  const [records, setRecords] = useState([]);
  const [reason, setReason] = useState('');
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [actionMsg, setActionMsg] = useState('');

  const loadWastage = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = await inventoryService.listWastage('admin', {
        reason: reason || undefined,
        page,
        size: 20,
      });
      setRecords(data?.content || []);
      setTotalPages(data?.totalPages || 0);
    } catch (err) {
      setError(err?.message || 'Unable to load wastage records.');
    } finally {
      setLoading(false);
    }
  }, [reason, page]);

  useEffect(() => {
    loadWastage();
  }, [loadWastage]);

  const handleApproveWastage = async (id) => {
    setActionMsg('');
    setError('');
    try {
      await inventoryService.approveWastage(id, 'Approved via Wastage Log');
      setActionMsg('Wastage approved and batch quantity deducted.');
      await loadWastage();
    } catch (err) {
      setError(err?.message || 'Unable to approve wastage record.');
    }
  };

  const handleRejectWastage = async (id) => {
    setActionMsg('');
    setError('');
    try {
      await inventoryService.rejectWastage(id, 'Rejected via Wastage Log');
      setActionMsg('Wastage record rejected.');
      await loadWastage();
    } catch (err) {
      setError(err?.message || 'Unable to reject wastage record.');
    }
  };

  return (
    <DashboardLayout
      title="Vegetable Wastage & Spoilage Log"
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'Admin' }, { label: 'Inventory' }, { label: 'Wastage' }]}
      navItems={navItems}
    >
      <div className="space-y-5">
        <div className="flex flex-wrap items-center justify-between gap-3 rounded-2xl border border-gray-100 bg-white p-4 shadow-sm">
          <div className="flex items-center gap-3">
            <select
              value={reason}
              onChange={(e) => {
                setReason(e.target.value);
                setPage(0);
              }}
              className="rounded-xl border border-gray-200 px-3 py-2 text-sm"
            >
              <option value="">All Wastage Reasons</option>
              {WASTAGE_REASON_OPTIONS.map((w) => (
                <option key={w.value} value={w.value}>
                  {w.label}
                </option>
              ))}
            </select>
            <p className="text-xs text-muted">
              Record new wastage directly from any active batch on the Stock Batches page.
            </p>
          </div>
          <div className="flex items-center gap-2">
            <Button variant="outline" size="sm" onClick={loadWastage}>
              <RefreshCw className="h-4 w-4" /> Refresh
            </Button>
            <Button
              variant="outline"
              size="sm"
              onClick={() => reportService.exportInventoryCsv('admin', 'wastage')}
            >
              <Download className="h-4 w-4" /> Export Wastage CSV
            </Button>
          </div>
        </div>

        {actionMsg && (
          <div className="rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm font-medium text-emerald-900">
            {actionMsg}
          </div>
        )}
        {error && <ErrorMessage message={error} onRetry={loadWastage} />}

        {loading ? (
          <LoadingSpinner label="Loading wastage history..." />
        ) : records.length === 0 ? (
          <EmptyState
            icon={Trash2}
            title="No wastage recorded"
            description="No spoiled, damaged, or rejected produce wastage records match this filter."
          />
        ) : (
          <div className="overflow-x-auto rounded-2xl border border-gray-100 bg-white shadow-sm">
            <table className="min-w-full divide-y divide-gray-100 text-left text-sm">
              <thead className="bg-mint-bg/60 text-xs font-semibold uppercase tracking-wider text-muted">
                <tr>
                  <th className="px-4 py-3">Date</th>
                  <th className="px-4 py-3">Product</th>
                  <th className="px-4 py-3">Batch</th>
                  <th className="px-4 py-3">Quantity</th>
                  <th className="px-4 py-3">Reason</th>
                  <th className="px-4 py-3">Cost Impact</th>
                  <th className="px-4 py-3">Status</th>
                  <th className="px-4 py-3">Recorded By</th>
                  {canManageWastage && <th className="px-4 py-3 text-right">Approval</th>}
                </tr>
              </thead>
              <tbody className="divide-y divide-gray-100">
                {records.map((r) => (
                  <tr key={r.id} className="hover:bg-surface/60">
                    <td className="px-4 py-3 text-xs text-muted">{r.wastageDate}</td>
                    <td className="px-4 py-3 font-semibold text-dark">{r.productName}</td>
                    <td className="px-4 py-3 font-mono text-xs">{r.batchNumber}</td>
                    <td className="px-4 py-3 font-semibold text-danger">
                      {formatQuantity(r.wastedQuantity, r.unit)}
                    </td>
                    <td className="px-4 py-3 text-xs font-semibold">{r.reason}</td>
                    <td className="px-4 py-3 font-semibold text-dark">
                      {r.estimatedCostImpact != null ? formatCurrency(r.estimatedCostImpact) : '-'}
                    </td>
                    <td className="px-4 py-3 text-xs">
                      <span
                        className={`rounded-full px-2 py-0.5 font-semibold ${
                          r.approvalStatus === 'APPROVED'
                            ? 'bg-emerald-100 text-primary'
                            : r.approvalStatus === 'REJECTED'
                              ? 'bg-red-100 text-danger'
                              : 'bg-amber-100 text-amber-800'
                        }`}
                      >
                        {r.approvalStatus || 'APPROVED'}
                      </span>
                    </td>
                    <td className="px-4 py-3 text-xs text-muted">{r.recordedByName}</td>
                    {canManageWastage && (
                      <td className="px-4 py-3 text-right">
                        {r.approvalStatus === 'PENDING_APPROVAL' ? (
                          <div className="inline-flex gap-1.5">
                            <button
                              type="button"
                              onClick={() => handleApproveWastage(r.id)}
                              className="rounded-lg bg-primary px-2.5 py-1 text-xs font-semibold text-white hover:bg-primary-dark"
                            >
                              Approve
                            </button>
                            <button
                              type="button"
                              onClick={() => handleRejectWastage(r.id)}
                              className="rounded-lg border border-red-200 px-2.5 py-1 text-xs font-semibold text-danger hover:bg-red-50"
                            >
                              Reject
                            </button>
                          </div>
                        ) : (
                          <span className="text-xs text-muted">—</span>
                        )}
                      </td>
                    )}
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}

        <Pagination currentPage={page} totalPages={totalPages} onPageChange={setPage} />
      </div>
    </DashboardLayout>
  );
}
