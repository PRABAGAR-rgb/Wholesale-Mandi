import { useCallback, useEffect, useState } from 'react';
import { CheckCircle2, RotateCcw } from 'lucide-react';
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

export default function PurchaseReturnManagement() {
  const { roles, permissions } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles, permissions);

  const [returns, setReturns] = useState([]);
  const [grns, setGrns] = useState([]);
  const [selectedGrnId, setSelectedGrnId] = useState('');
  const [reason, setReason] = useState('Quality rejection after mandi arrival inspection');
  const [items, setItems] = useState([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [feedback, setFeedback] = useState('');

  const loadData = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const [retRes, grnRes] = await Promise.all([
        erpService.listPurchaseReturns({ page, size: 15 }),
        erpService.listGoodsReceipts({ page: 0, size: 50 }),
      ]);
      setReturns(retRes?.content || []);
      setTotalPages(retRes?.totalPages || 0);
      setTotalElements(retRes?.totalElements || 0);
      setGrns(grnRes?.content || []);
    } catch (err) {
      setError(err?.message || 'Unable to load supplier purchase returns.');
    } finally {
      setLoading(false);
    }
  }, [page]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const handleSelectGrn = (grnId) => {
    setSelectedGrnId(grnId);
    const matched = grns.find((g) => String(g.id) === String(grnId));
    if (!matched) {
      setItems([]);
      return;
    }
    setItems(
      (matched.items || []).map((it) => ({
        goodsReceiptItemId: it.id,
        productName: it.productName,
        acceptedQuantity: it.acceptedQuantity,
        returnedQuantity: '0',
        previouslyAccepted: true,
        reason: 'Damaged / spoiled crate',
      }))
    );
  };

  const handleCreateReturn = async (e) => {
    e.preventDefault();
    const grn = grns.find((g) => String(g.id) === String(selectedGrnId));
    if (!grn) return;
    const validItems = items.filter((i) => Number(i.returnedQuantity || 0) > 0);
    if (!validItems.length) {
      setError('Enter returned quantity for at least one item.');
      return;
    }
    setError('');
    setFeedback('');
    try {
      const created = await erpService.createPurchaseReturn({
        supplierId: grn.supplierId,
        purchaseOrderId: grn.purchaseOrderId,
        goodsReceiptId: grn.id,
        reason: reason.trim(),
        items: validItems.map((i) => ({
          goodsReceiptItemId: i.goodsReceiptItemId,
          returnedQuantity: Number(i.returnedQuantity),
          previouslyAccepted: i.previouslyAccepted,
          reason: i.reason,
        })),
      });
      setFeedback(`Purchase return ${created.returnNumber} recorded (${created.status}).`);
      setSelectedGrnId('');
      setItems([]);
      await loadData();
    } catch (err) {
      setError(err?.message || 'Failed to record purchase return.');
    }
  };

  const handleComplete = async (id) => {
    setError('');
    setFeedback('');
    try {
      await erpService.completePurchaseReturn(id);
      setFeedback('Supplier credit note posted and purchase return completed.');
      await loadData();
    } catch (err) {
      setError(err?.message || 'Unable to complete purchase return.');
    }
  };

  return (
    <DashboardLayout
      title="Supplier Purchase Returns"
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'Purchases' }, { label: 'Purchase Returns' }]}
      navItems={navItems}
    >
      <div className="space-y-6">
        {feedback && (
          <div className="rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm font-medium text-emerald-900">
            {feedback}
          </div>
        )}
        {error && <ErrorMessage message={error} onRetry={loadData} />}

        <form onSubmit={handleCreateReturn} className="rounded-2xl border border-gray-200 bg-white p-6 shadow-xs space-y-4">
          <h2 className="font-display text-lg font-bold text-dark">Initiate Supplier Purchase Return</h2>
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <div>
              <label className="block text-xs font-semibold text-dark">Select Goods Receipt (GRN)</label>
              <select
                value={selectedGrnId}
                onChange={(e) => handleSelectGrn(e.target.value)}
                className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
              >
                <option value="">Choose GRN...</option>
                {grns.map((g) => (
                  <option key={g.id} value={g.id}>
                    {g.grnNumber} — {g.supplierName} ({g.poNumber})
                  </option>
                ))}
              </select>
            </div>
            <div>
              <label className="block text-xs font-semibold text-dark">Return Reason</label>
              <input
                type="text"
                value={reason}
                onChange={(e) => setReason(e.target.value)}
                required
                className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
              />
            </div>
          </div>

          {items.length > 0 && (
            <div className="space-y-2 border-t border-gray-200 pt-3">
              {items.map((it, idx) => (
                <div key={it.goodsReceiptItemId} className="grid grid-cols-1 gap-3 rounded-xl border border-gray-200 bg-surface/50 p-3 sm:grid-cols-4">
                  <div>
                    <p className="text-xs font-bold text-dark">{it.productName}</p>
                    <p className="text-[11px] text-muted">GRN Accepted: {it.acceptedQuantity}</p>
                  </div>
                  <div>
                    <label className="block text-[11px] font-semibold text-muted">Return Qty</label>
                    <input
                      type="number"
                      step="0.001"
                      min="0"
                      value={it.returnedQuantity}
                      onChange={(e) =>
                        setItems((prev) =>
                          prev.map((row, i) => (i === idx ? { ...row, returnedQuantity: e.target.value } : row))
                        )
                      }
                      className="mt-1 w-full rounded-lg border border-gray-200 bg-white px-2.5 py-1 text-sm"
                    />
                  </div>
                  <div className="flex items-end pb-1">
                    <label className="inline-flex items-center gap-2 text-xs font-medium text-dark">
                      <input
                        type="checkbox"
                        checked={it.previouslyAccepted}
                        onChange={(e) =>
                          setItems((prev) =>
                            prev.map((row, i) => (i === idx ? { ...row, previouslyAccepted: e.target.checked } : row))
                          )
                        }
                      />
                      Deduct from Accepted Batch
                    </label>
                  </div>
                  <div>
                    <label className="block text-[11px] font-semibold text-muted">Line Reason</label>
                    <input
                      type="text"
                      value={it.reason}
                      onChange={(e) =>
                        setItems((prev) =>
                          prev.map((row, i) => (i === idx ? { ...row, reason: e.target.value } : row))
                        )
                      }
                      className="mt-1 w-full rounded-lg border border-gray-200 bg-white px-2.5 py-1 text-sm"
                    />
                  </div>
                </div>
              ))}
              <Button type="submit" size="sm">Create Purchase Return</Button>
            </div>
          )}
        </form>

        {loading ? (
          <LoadingSpinner label="Loading purchase returns..." />
        ) : returns.length === 0 ? (
          <EmptyState icon={RotateCcw} title="No supplier returns recorded" description="Damaged or rejected procurement batches returned to suppliers appear here." />
        ) : (
          <div className="overflow-x-auto rounded-2xl border border-gray-200 bg-white shadow-xs">
            <table className="min-w-full divide-y divide-gray-200 text-sm">
              <thead className="bg-surface text-left text-xs font-semibold uppercase text-muted">
                <tr>
                  <th className="px-4 py-3">Return # / PO</th>
                  <th className="px-4 py-3">Supplier</th>
                  <th className="px-4 py-3">Status</th>
                  <th className="px-4 py-3 text-right">Credit Amount</th>
                  <th className="px-4 py-3 text-right">Action</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-gray-100">
                {returns.map((pr) => (
                  <tr key={pr.id}>
                    <td className="px-4 py-3 text-xs">
                      <p className="font-bold text-primary">{pr.returnNumber}</p>
                      <p className="text-muted">{pr.poNumber} {pr.grnNumber ? `· ${pr.grnNumber}` : ''}</p>
                    </td>
                    <td className="px-4 py-3 font-medium text-dark">{pr.supplierName}</td>
                    <td className="px-4 py-3 text-xs">
                      <span className="rounded-full bg-mint-bg px-2.5 py-0.5 font-semibold text-primary">
                        {pr.status}
                      </span>
                    </td>
                    <td className="px-4 py-3 text-right font-bold">{formatCurrency(pr.totalCreditAmount)}</td>
                    <td className="px-4 py-3 text-right">
                      {pr.status !== 'COMPLETED' && (
                        <button
                          type="button"
                          onClick={() => handleComplete(pr.id)}
                          className="inline-flex items-center gap-1 rounded-lg bg-primary px-2.5 py-1 text-xs font-semibold text-white hover:bg-primary-dark"
                        >
                          <CheckCircle2 className="h-3.5 w-3.5" /> Complete &amp; Credit Supplier
                        </button>
                      )}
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
