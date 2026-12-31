import { useEffect, useState } from 'react';
import { CheckCircle2, RefreshCw, XCircle } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { getNavConfigForRoles } from '../../components/dashboard/dashboardNavConfig';
import Button from '../../components/common/Button';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import { useAuth } from '../../hooks/useAuth';
import { forecastService } from '../../services/forecastService';
import { formatCurrency } from '../../utils/currencyFormatter';

export default function SmartReplenishment() {
  const { roles, permissions } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles, permissions);

  const [items, setItems] = useState([]);
  const [loading, setLoading] = useState(true);
  const [scanning, setScanning] = useState(false);
  const [error, setError] = useState('');

  const load = async () => {
    setLoading(true);
    setError('');
    try {
      setItems(await forecastService.getReplenishment());
    } catch (err) {
      setError(err?.message || 'Unable to load replenishment suggestions.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
  }, []);

  const handleGenerate = async () => {
    setScanning(true);
    try {
      setItems(await forecastService.generateReplenishment());
    } catch (err) {
      setError(err?.message || 'Replenishment generation failed.');
    } finally {
      setScanning(false);
    }
  };

  const handleApprove = async (id) => {
    try {
      await forecastService.approveReplenishment(id, { createDraftPurchaseOrder: true, reviewNotes: 'Approved via Smart Replenishment queue' });
      await load();
    } catch (err) {
      setError(err?.message || 'Failed to approve replenishment suggestion.');
    }
  };

  const handleReject = async (id) => {
    try {
      await forecastService.rejectReplenishment(id, { reason: 'Deferred by procurement manager' });
      await load();
    } catch (err) {
      setError(err?.message || 'Failed to reject replenishment suggestion.');
    }
  };

  return (
    <DashboardLayout
      title="Smart Stock Replenishment (Approval Required)"
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'Intelligence' }, { label: 'Smart Replenishment' }]}
      navItems={navItems}
    >
      <div className="space-y-6">
        <div className="flex flex-wrap items-center justify-between gap-3 rounded-2xl border border-emerald-100 bg-white p-4 shadow-sm">
          <p className="text-xs text-gray-600">
            Zero-Auto-PO guardrail: Approving creates a <strong>DRAFT Purchase Order</strong> that still goes through standard procurement approval.
          </p>
          <Button variant="primary" size="sm" onClick={handleGenerate} disabled={scanning}>
            <RefreshCw className={`h-4 w-4 ${scanning ? 'animate-spin' : ''}`} />
            Scan Stock & Generate Suggestions
          </Button>
        </div>

        {loading ? (
          <LoadingSpinner label="Analyzing reorder points & safety stock..." />
        ) : error ? (
          <ErrorMessage message={error} onRetry={load} />
        ) : (
          <div className="overflow-x-auto rounded-2xl border border-gray-100 bg-white shadow-sm">
            <table className="min-w-full divide-y divide-gray-200 text-sm">
              <thead className="bg-emerald-50/70 text-left text-xs font-semibold uppercase text-emerald-900">
                <tr>
                  <th className="px-4 py-3">Vegetable</th>
                  <th className="px-4 py-3">Available / ROP</th>
                  <th className="px-4 py-3">Suggested Order</th>
                  <th className="px-4 py-3">Est. Cost</th>
                  <th className="px-4 py-3">Urgency</th>
                  <th className="px-4 py-3">Status</th>
                  <th className="px-4 py-3">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-gray-100">
                {items.map((r) => (
                  <tr key={r.id} className="hover:bg-gray-50">
                    <td className="px-4 py-3 font-medium">
                      {r.productName}
                      <p className="text-xs text-gray-500">{r.rationale}</p>
                    </td>
                    <td className="px-4 py-3">{Number(r.currentAvailableQtyKg).toFixed(1)} / {Number(r.reorderPointKg).toFixed(1)} kg</td>
                    <td className="px-4 py-3 font-bold text-emerald-800">{Number(r.suggestedOrderQtyKg).toFixed(1)} kg</td>
                    <td className="px-4 py-3">{formatCurrency(r.estimatedTotalCost)}</td>
                    <td className="px-4 py-3"><span className="rounded bg-amber-100 px-2 py-0.5 text-xs font-bold text-amber-800">{r.urgencyLevel}</span></td>
                    <td className="px-4 py-3 text-xs font-semibold">
                      {r.status}
                      {r.draftPurchaseOrderId ? ` (PO #${r.draftPurchaseOrderId})` : ''}
                    </td>
                    <td className="px-4 py-3">
                      {r.status === 'PENDING_REVIEW' && (
                        <div className="flex items-center gap-2">
                          <Button size="sm" variant="primary" onClick={() => handleApprove(r.id)}>
                            <CheckCircle2 className="h-3.5 w-3.5" /> Draft PO
                          </Button>
                          <Button size="sm" variant="outline" onClick={() => handleReject(r.id)}>
                            <XCircle className="h-3.5 w-3.5" /> Reject
                          </Button>
                        </div>
                      )}
                    </td>
                  </tr>
                ))}
                {items.length === 0 && (
                  <tr><td colSpan={7} className="px-4 py-6 text-center text-gray-500">All active SKUs currently meet safety stock thresholds.</td></tr>
                )}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </DashboardLayout>
  );
}
