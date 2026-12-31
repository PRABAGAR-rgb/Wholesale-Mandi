import { useCallback, useEffect, useState } from 'react';
import { CheckCircle2, ClipboardCheck, RotateCcw, XCircle } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { getNavConfigForRoles } from '../../components/dashboard/dashboardNavConfig';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import EmptyState from '../../components/common/EmptyState';
import Pagination from '../../components/common/Pagination';
import Button from '../../components/common/Button';
import { useAuth } from '../../hooks/useAuth';
import { erpService } from '../../services/erpService';
import { formatCurrency } from '../../utils/currencyFormatter';

export default function ReturnManagement() {
  const { roles, permissions } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles, permissions);

  const [returns, setReturns] = useState([]);
  const [status, setStatus] = useState('');
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [inspectTarget, setInspectTarget] = useState(null);
  const [dispositions, setDispositions] = useState([]);
  const [adminNotes, setAdminNotes] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [feedback, setFeedback] = useState('');

  const loadReturns = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const res = await erpService.listAdminCustomerReturns({ status: status || undefined, page, size: 15 });
      setReturns(res?.content || []);
      setTotalPages(res?.totalPages || 0);
      setTotalElements(res?.totalElements || 0);
    } catch (err) {
      setError(err?.message || 'Unable to load customer returns.');
    } finally {
      setLoading(false);
    }
  }, [status, page]);

  useEffect(() => {
    loadReturns();
  }, [loadReturns]);

  const startInspect = (ret) => {
    setInspectTarget(ret);
    setAdminNotes(ret.adminNotes || '');
    setDispositions(
      (ret.items || []).map((it) => ({
        returnItemId: it.id,
        productName: it.productName,
        returnedQuantity: it.returnedQuantity,
        disposition: it.disposition || 'SELLABLE',
        inspectionNotes: it.inspectionNotes || '',
      }))
    );
  };

  const handleInspectSubmit = async (e) => {
    e.preventDefault();
    if (!inspectTarget) return;
    setError('');
    setFeedback('');
    try {
      await erpService.inspectCustomerReturn(inspectTarget.id, {
        adminNotes: adminNotes.trim() || null,
        items: dispositions.map((d) => ({
          returnItemId: d.returnItemId,
          disposition: d.disposition,
          inspectionNotes: d.inspectionNotes.trim() || null,
        })),
      });
      setFeedback(`Inspection completed for ${inspectTarget.returnNumber}. Inventory & customer refund credit updated.`);
      setInspectTarget(null);
      await loadReturns();
    } catch (err) {
      setError(err?.message || 'Inspection submission failed.');
    }
  };

  return (
    <DashboardLayout
      title="Customer Return Management"
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'Sales' }, { label: 'Customer Returns' }]}
      navItems={navItems}
    >
      <div className="space-y-6">
        <div className="flex justify-end">
          <select
            value={status}
            onChange={(e) => {
              setStatus(e.target.value);
              setPage(0);
            }}
            className="rounded-xl border border-gray-200 bg-white px-3 py-2 text-sm"
          >
            <option value="">All Return Statuses</option>
            <option value="REQUESTED">REQUESTED</option>
            <option value="APPROVED">APPROVED</option>
            <option value="RECEIVED">RECEIVED</option>
            <option value="COMPLETED">COMPLETED</option>
            <option value="REJECTED">REJECTED</option>
          </select>
        </div>

        {feedback && (
          <div className="rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm font-medium text-emerald-900">
            {feedback}
          </div>
        )}
        {error && <ErrorMessage message={error} onRetry={loadReturns} />}

        {inspectTarget && (
          <form onSubmit={handleInspectSubmit} className="rounded-2xl border border-emerald-200 bg-white p-6 shadow-xs space-y-4">
            <div className="flex items-center justify-between">
              <h2 className="font-display text-lg font-bold text-dark">
                Inspect Return Quality — {inspectTarget.returnNumber}
              </h2>
              <button type="button" onClick={() => setInspectTarget(null)} className="text-xs font-semibold text-muted hover:underline">
                Cancel
              </button>
            </div>
            <p className="text-xs text-muted">
              Only items marked <strong>SELLABLE</strong> are restored to inventory batches; damaged/discarded items post loss without inflating sellable stock.
            </p>
            {dispositions.map((d, idx) => (
              <div key={d.returnItemId} className="grid grid-cols-1 gap-3 rounded-xl border border-gray-200 bg-surface/50 p-3 sm:grid-cols-3">
                <div>
                  <p className="text-xs font-bold text-dark">{d.productName}</p>
                  <p className="text-[11px] text-muted">Returned Qty: {d.returnedQuantity}</p>
                </div>
                <div>
                  <label className="block text-[11px] font-semibold text-muted">Inspection Disposition</label>
                  <select
                    value={d.disposition}
                    onChange={(e) =>
                      setDispositions((prev) =>
                        prev.map((row, i) => (i === idx ? { ...row, disposition: e.target.value } : row))
                      )
                    }
                    className="mt-1 w-full rounded-lg border border-gray-200 bg-white px-2.5 py-1 text-sm"
                  >
                    <option value="SELLABLE">SELLABLE (Restore Batch Stock)</option>
                    <option value="DAMAGED">DAMAGED (No Stock Restore)</option>
                    <option value="QUARANTINED">QUARANTINED</option>
                    <option value="DISCARDED">DISCARDED (Spoiled)</option>
                  </select>
                </div>
                <div>
                  <label className="block text-[11px] font-semibold text-muted">Inspection Note</label>
                  <input
                    type="text"
                    value={d.inspectionNotes}
                    onChange={(e) =>
                      setDispositions((prev) =>
                        prev.map((row, i) => (i === idx ? { ...row, inspectionNotes: e.target.value } : row))
                      )
                    }
                    className="mt-1 w-full rounded-lg border border-gray-200 bg-white px-2.5 py-1 text-sm"
                  />
                </div>
              </div>
            ))}
            <div>
              <label className="block text-xs font-semibold text-dark">Admin Inspection Remarks</label>
              <input
                type="text"
                value={adminNotes}
                onChange={(e) => setAdminNotes(e.target.value)}
                className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
              />
            </div>
            <Button type="submit" size="sm">
              <ClipboardCheck className="h-4 w-4" /> Complete Inspection &amp; Credit Ledger
            </Button>
          </form>
        )}

        {loading ? (
          <LoadingSpinner label="Loading customer returns..." />
        ) : returns.length === 0 ? (
          <EmptyState icon={RotateCcw} title="No customer return requests" description="Wholesale customer return claims will appear here." />
        ) : (
          <div className="overflow-x-auto rounded-2xl border border-gray-200 bg-white shadow-xs">
            <table className="min-w-full divide-y divide-gray-200 text-sm">
              <thead className="bg-surface text-left text-xs font-semibold uppercase text-muted">
                <tr>
                  <th className="px-4 py-3">Return # / Order</th>
                  <th className="px-4 py-3">Customer</th>
                  <th className="px-4 py-3">Reason</th>
                  <th className="px-4 py-3">Status</th>
                  <th className="px-4 py-3 text-right">Refund Credit</th>
                  <th className="px-4 py-3 text-right">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-gray-100">
                {returns.map((r) => (
                  <tr key={r.id}>
                    <td className="px-4 py-3 text-xs">
                      <p className="font-bold text-primary">{r.returnNumber}</p>
                      <p className="text-muted">{r.orderNumber}</p>
                    </td>
                    <td className="px-4 py-3 font-medium text-dark">{r.customerName}</td>
                    <td className="px-4 py-3 text-xs">{r.reason}</td>
                    <td className="px-4 py-3 text-xs">
                      <span className="rounded-full bg-mint-bg px-2.5 py-0.5 font-semibold text-primary">
                        {r.status}
                      </span>
                    </td>
                    <td className="px-4 py-3 text-right font-bold">{formatCurrency(r.totalRefundCredit)}</td>
                    <td className="px-4 py-3 text-right">
                      <div className="inline-flex gap-1.5">
                        {r.status === 'REQUESTED' && (
                          <>
                            <button
                              type="button"
                              onClick={async () => {
                                await erpService.approveCustomerReturn(r.id, 'Approved for quality inspection');
                                setFeedback(`Approved ${r.returnNumber}.`);
                                loadReturns();
                              }}
                              className="inline-flex items-center gap-1 rounded-lg bg-primary px-2.5 py-1 text-xs font-semibold text-white hover:bg-primary-dark"
                            >
                              <CheckCircle2 className="h-3.5 w-3.5" /> Approve
                            </button>
                            <button
                              type="button"
                              onClick={async () => {
                                await erpService.rejectCustomerReturn(r.id, 'Return claim rejected after verification');
                                setFeedback(`Rejected ${r.returnNumber}.`);
                                loadReturns();
                              }}
                              className="inline-flex items-center gap-1 rounded-lg border border-red-200 px-2.5 py-1 text-xs font-semibold text-danger hover:bg-red-50"
                            >
                              <XCircle className="h-3.5 w-3.5" /> Reject
                            </button>
                          </>
                        )}
                        {['APPROVED', 'RECEIVED'].includes(r.status) && (
                          <button
                            type="button"
                            onClick={() => startInspect(r)}
                            className="inline-flex items-center gap-1 rounded-lg border border-primary px-2.5 py-1 text-xs font-semibold text-primary hover:bg-mint-bg"
                          >
                            <ClipboardCheck className="h-3.5 w-3.5" /> Inspect
                          </button>
                        )}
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
