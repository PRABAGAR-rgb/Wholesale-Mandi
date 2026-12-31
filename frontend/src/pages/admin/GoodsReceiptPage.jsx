import { useCallback, useEffect, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { PackageCheck } from 'lucide-react';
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

export default function GoodsReceiptPage() {
  const [searchParams] = useSearchParams();
  const initialPoId = searchParams.get('poId') || '';

  const { roles, permissions } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles, permissions);

  const [receivablePos, setReceivablePos] = useState([]);
  const [selectedPoId, setSelectedPoId] = useState(initialPoId);
  const [selectedPo, setSelectedPo] = useState(null);
  const [grnItems, setGrnItems] = useState([]);
  const [inspectionNotes, setInspectionNotes] = useState('');
  const [receivedDate, setReceivedDate] = useState(() => new Date().toISOString().slice(0, 10));

  const [receipts, setReceipts] = useState([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');
  const [feedback, setFeedback] = useState('');

  const loadReceiptsAndPos = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const [grnRes, poRes] = await Promise.all([
        erpService.listGoodsReceipts({ page, size: 10 }),
        erpService.listPurchases({ size: 50 }),
      ]);
      setReceipts(grnRes?.content || []);
      setTotalPages(grnRes?.totalPages || 0);
      setTotalElements(grnRes?.totalElements || 0);

      const eligible = (poRes?.content || []).filter((p) =>
        ['APPROVED', 'SENT_TO_SUPPLIER', 'PARTIALLY_RECEIVED'].includes(p.purchaseStatus)
      );
      setReceivablePos(eligible);
    } catch (err) {
      setError(err?.message || 'Unable to load goods receipts.');
    } finally {
      setLoading(false);
    }
  }, [page]);

  useEffect(() => {
    loadReceiptsAndPos();
  }, [loadReceiptsAndPos]);

  useEffect(() => {
    if (!selectedPoId) {
      setSelectedPo(null);
      setGrnItems([]);
      return;
    }
    erpService
      .getPurchase(selectedPoId)
      .then((po) => {
        setSelectedPo(po);
        const rows = (po?.items || [])
          .filter((it) => Number(it.remainingReceivableQuantity) > 0)
          .map((it) => ({
            purchaseOrderItemId: it.id,
            productName: it.productNameSnapshot,
            remaining: it.remainingReceivableQuantity,
            receivedQuantity: String(it.remainingReceivableQuantity),
            acceptedQuantity: String(it.remainingReceivableQuantity),
            rejectedQuantity: '0',
            damagedQuantity: '0',
            batchNumber: '',
            harvestDate: '',
            expiryDate: '',
            inspectionNotes: '',
          }));
        setGrnItems(rows);
      })
      .catch((err) => setError(err?.message || 'Unable to load PO items.'));
  }, [selectedPoId]);

  const updateRow = (idx, key, val) => {
    setGrnItems((prev) => prev.map((r, i) => (i === idx ? { ...r, [key]: val } : r)));
  };

  const handleCreateGrn = async (e) => {
    e.preventDefault();
    if (!selectedPoId || grnItems.length === 0) return;
    setError('');
    setFeedback('');
    setSubmitting(true);
    try {
      const idempotencyKey =
        typeof crypto !== 'undefined' && crypto.randomUUID
          ? crypto.randomUUID()
          : `grn-${Date.now()}`;
      const created = await erpService.createGoodsReceipt({
        purchaseOrderId: Number(selectedPoId),
        idempotencyKey,
        receivedDate,
        inspectionNotes: inspectionNotes.trim() || null,
        items: grnItems
          .filter((r) => Number(r.receivedQuantity || 0) > 0)
          .map((r) => ({
            purchaseOrderItemId: r.purchaseOrderItemId,
            receivedQuantity: Number(r.receivedQuantity),
            acceptedQuantity: Number(r.acceptedQuantity || 0),
            rejectedQuantity: Number(r.rejectedQuantity || 0),
            damagedQuantity: Number(r.damagedQuantity || 0),
            batchNumber: r.batchNumber.trim() || null,
            harvestDate: r.harvestDate || null,
            expiryDate: r.expiryDate || null,
            inspectionNotes: r.inspectionNotes.trim() || null,
          })),
      });
      setFeedback(`Goods Receipt ${created.grnNumber} recorded! Accepted stock added to Inventory Batches and Supplier Payable Ledger updated.`);
      setSelectedPoId('');
      setInspectionNotes('');
      await loadReceiptsAndPos();
    } catch (err) {
      setError(err?.message || 'Failed to record goods receipt.');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <DashboardLayout
      title="Goods Receipt Notes (GRN)"
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'Purchases' }, { label: 'Goods Receipts' }]}
      navItems={navItems}
    >
      <div className="space-y-6">
        {feedback && (
          <div className="rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm font-medium text-emerald-900">
            {feedback}
          </div>
        )}
        {error && <ErrorMessage message={error} onRetry={loadReceiptsAndPos} />}

        {/* Record New GRN Panel */}
        <form onSubmit={handleCreateGrn} className="rounded-2xl border border-gray-200 bg-white p-6 shadow-xs space-y-4">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <div>
              <h2 className="font-display text-lg font-bold text-dark">Record Vegetable Receiving &amp; Inspection</h2>
              <p className="text-xs text-muted">
                Only accepted quantities enter active sellable inventory batches with proportional landed procurement cost.
              </p>
            </div>
          </div>

          <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
            <div>
              <label className="block text-xs font-semibold text-dark">Select Approved Purchase Order</label>
              <select
                value={selectedPoId}
                onChange={(e) => setSelectedPoId(e.target.value)}
                className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
              >
                <option value="">Choose PO to receive...</option>
                {receivablePos.map((p) => (
                  <option key={p.id} value={p.id}>
                    {p.poNumber} — {p.supplierName} ({p.purchaseStatus})
                  </option>
                ))}
              </select>
            </div>
            <div>
              <label className="block text-xs font-semibold text-dark">Received Date</label>
              <input
                type="date"
                value={receivedDate}
                onChange={(e) => setReceivedDate(e.target.value)}
                className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
              />
            </div>
            <div>
              <label className="block text-xs font-semibold text-dark">Inspection Summary</label>
              <input
                type="text"
                value={inspectionNotes}
                onChange={(e) => setInspectionNotes(e.target.value)}
                placeholder="Crate weight check, moisture/quality note..."
                className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
              />
            </div>
          </div>

          {selectedPo && grnItems.length > 0 && (
            <div className="space-y-3 border-t border-gray-200 pt-4">
              {grnItems.map((row, idx) => (
                <div key={row.purchaseOrderItemId} className="grid grid-cols-2 gap-3 rounded-xl border border-gray-200 bg-surface/60 p-3 sm:grid-cols-7">
                  <div className="col-span-2">
                    <p className="text-xs font-bold text-dark">{row.productName}</p>
                    <p className="text-[11px] text-muted">Remaining to receive: {row.remaining}</p>
                  </div>
                  <div>
                    <label className="block text-[11px] font-semibold text-muted">Received Qty</label>
                    <input
                      type="number"
                      step="0.001"
                      value={row.receivedQuantity}
                      onChange={(e) => updateRow(idx, 'receivedQuantity', e.target.value)}
                      className="mt-1 w-full rounded-lg border border-gray-200 bg-white px-2 py-1 text-sm"
                    />
                  </div>
                  <div>
                    <label className="block text-[11px] font-semibold text-muted">Accepted Qty</label>
                    <input
                      type="number"
                      step="0.001"
                      value={row.acceptedQuantity}
                      onChange={(e) => updateRow(idx, 'acceptedQuantity', e.target.value)}
                      className="mt-1 w-full rounded-lg border border-gray-200 bg-white px-2 py-1 text-sm"
                    />
                  </div>
                  <div>
                    <label className="block text-[11px] font-semibold text-muted">Rejected Qty</label>
                    <input
                      type="number"
                      step="0.001"
                      value={row.rejectedQuantity}
                      onChange={(e) => updateRow(idx, 'rejectedQuantity', e.target.value)}
                      className="mt-1 w-full rounded-lg border border-gray-200 bg-white px-2 py-1 text-sm"
                    />
                  </div>
                  <div>
                    <label className="block text-[11px] font-semibold text-muted">Damaged Qty</label>
                    <input
                      type="number"
                      step="0.001"
                      value={row.damagedQuantity}
                      onChange={(e) => updateRow(idx, 'damagedQuantity', e.target.value)}
                      className="mt-1 w-full rounded-lg border border-gray-200 bg-white px-2 py-1 text-sm"
                    />
                  </div>
                  <div>
                    <label className="block text-[11px] font-semibold text-muted">Expiry Date</label>
                    <input
                      type="date"
                      value={row.expiryDate}
                      onChange={(e) => updateRow(idx, 'expiryDate', e.target.value)}
                      className="mt-1 w-full rounded-lg border border-gray-200 bg-white px-2 py-1 text-xs"
                    />
                  </div>
                </div>
              ))}
              <div className="flex justify-end">
                <Button type="submit" disabled={submitting}>
                  <PackageCheck className="h-4 w-4" /> {submitting ? 'Processing GRN...' : 'Confirm Goods Receipt'}
                </Button>
              </div>
            </div>
          )}
        </form>

        {/* GRN History */}
        {loading ? (
          <LoadingSpinner label="Loading goods receipt records..." />
        ) : receipts.length === 0 ? (
          <EmptyState
            icon={PackageCheck}
            title="No Goods Receipts recorded yet"
            description="Once a purchase order is approved, record received batches here."
          />
        ) : (
          <div className="overflow-x-auto rounded-2xl border border-gray-200 bg-white shadow-xs">
            <table className="min-w-full divide-y divide-gray-200 text-sm">
              <thead className="bg-surface text-left text-xs font-semibold uppercase text-muted">
                <tr>
                  <th className="px-4 py-3">GRN #</th>
                  <th className="px-4 py-3">PO # / Supplier</th>
                  <th className="px-4 py-3">Received Date</th>
                  <th className="px-4 py-3 text-right">Accepted</th>
                  <th className="px-4 py-3 text-right">Rejected / Damaged</th>
                  <th className="px-4 py-3 text-right">Allocated Charges</th>
                  <th className="px-4 py-3 text-right">Total Landed Cost</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-gray-100">
                {receipts.map((grn) => (
                  <tr key={grn.id} className="hover:bg-mint-bg/30">
                    <td className="px-4 py-3 font-bold text-primary">{grn.grnNumber}</td>
                    <td className="px-4 py-3">
                      <p className="font-semibold text-dark">{grn.poNumber}</p>
                      <p className="text-xs text-muted">{grn.supplierName}</p>
                    </td>
                    <td className="px-4 py-3 text-xs text-muted">{grn.receivedDate}</td>
                    <td className="px-4 py-3 text-right font-semibold text-primary">{grn.totalAcceptedQuantity}</td>
                    <td className="px-4 py-3 text-right text-danger">
                      {grn.totalRejectedQuantity} / {grn.totalDamagedQuantity}
                    </td>
                    <td className="px-4 py-3 text-right">{formatCurrency(grn.allocatedProcurementCost)}</td>
                    <td className="px-4 py-3 text-right font-bold text-dark">
                      {formatCurrency(grn.totalLandedCost)}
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
