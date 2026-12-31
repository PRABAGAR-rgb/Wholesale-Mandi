import { useCallback, useEffect, useState } from 'react';
import {
  ArrowDownUp,
  Boxes,
  Plus,
  RefreshCw,
  Trash2,
} from 'lucide-react';
import Button from '../common/Button';
import ConfirmDialog from '../common/ConfirmDialog';
import EmptyState from '../common/EmptyState';
import ErrorMessage from '../common/ErrorMessage';
import LoadingSpinner from '../common/LoadingSpinner';
import Modal from '../common/Modal';
import Pagination from '../common/Pagination';
import { inventoryService } from '../../services/inventoryService';
import { formatCurrency, formatQuantity, formatUnitLabel } from '../../utils/currencyFormatter';
import {
  BatchStatusBadge,
  StockLevelBadge,
} from './StatusBadges';
import {
  FRESHNESS_OPTIONS,
  QUALITY_GRADE_OPTIONS,
  WASTAGE_REASON_OPTIONS,
} from '../../constants/inventoryOptions';

export default function StockManagementView({ scope = 'admin', defaultTab = 'summary' }) {
  const [tab, setTab] = useState(defaultTab);
  const [products, setProducts] = useState([]);
  const [batches, setBatches] = useState([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [search, setSearch] = useState('');
  const [stockFilter, setStockFilter] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [banner, setBanner] = useState('');

  // Receive Stock Modal
  const [receiveModalOpen, setReceiveModalOpen] = useState(false);
  const [receiveForm, setReceiveForm] = useState({
    productId: '',
    quantity: '',
    purchaseCostPerUnit: '',
    batchNumber: '',
    harvestDate: '',
    receivedDate: new Date().toISOString().slice(0, 10),
    expiryDate: '',
    qualityGrade: 'GRADE_A',
    freshnessLevel: 'FRESH',
    storageLocation: '',
    inspectionNotes: '',
  });
  const [allProductOptions, setAllProductOptions] = useState([]);

  // Adjust Stock Modal
  const [adjustTarget, setAdjustTarget] = useState(null);
  const [adjustForm, setAdjustForm] = useState({
    adjustmentType: 'ADJUSTMENT_IN',
    quantity: '',
    reason: '',
    remarks: '',
  });
  const [confirmAdjust, setConfirmAdjust] = useState(false);

  // Wastage Modal
  const [wastageTarget, setWastageTarget] = useState(null);
  const [wastageForm, setWastageForm] = useState({
    wastedQuantity: '',
    reason: 'SPOILED',
    description: '',
    wastageDate: new Date().toISOString().slice(0, 10),
  });

  const [submitting, setSubmitting] = useState(false);

  const loadData = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const [invData, batchData, prodDropdown] = await Promise.all([
        inventoryService.listInventory(scope, {
          search: search.trim() || undefined,
          stockFilter: stockFilter || undefined,
          page,
          size: 15,
        }),
        inventoryService.listBatches(scope, {
          search: search.trim() || undefined,
          page,
          size: 15,
        }),
        inventoryService.listManagedProducts(scope, { size: 100 }),
      ]);
      setProducts(invData?.content || []);
      setBatches(batchData?.content || []);
      setTotalPages(
        Math.max(
          tab === 'batches' ? batchData?.totalPages || 0 : invData?.totalPages || 0,
          0
        )
      );
      setAllProductOptions(prodDropdown?.content || []);
    } catch (err) {
      setError(err?.message || 'Unable to load inventory data.');
    } finally {
      setLoading(false);
    }
  }, [scope, search, stockFilter, page, tab]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const selectedReceiveProduct = allProductOptions.find(
    (p) => String(p.id) === String(receiveForm.productId)
  );
  const expectedStockAfterReceive = selectedReceiveProduct
    ? Number(selectedReceiveProduct.sellableStock || 0) + Number(receiveForm.quantity || 0)
    : null;

  const expectedBatchAfterAdjust = adjustTarget
    ? adjustForm.adjustmentType === 'ADJUSTMENT_IN'
      ? Number(adjustTarget.sellableQuantity || 0) + Number(adjustForm.quantity || 0)
      : Math.max(0, Number(adjustTarget.sellableQuantity || 0) - Number(adjustForm.quantity || 0))
    : null;

  const handleReceiveSubmit = async (e) => {
    e.preventDefault();
    setSubmitting(true);
    setError('');
    try {
      await inventoryService.receiveStock(scope, {
        productId: Number(receiveForm.productId),
        quantity: Number(receiveForm.quantity),
        purchaseCostPerUnit: Number(receiveForm.purchaseCostPerUnit),
        batchNumber: receiveForm.batchNumber.trim() || null,
        harvestDate: receiveForm.harvestDate || null,
        receivedDate: receiveForm.receivedDate || null,
        expiryDate: receiveForm.expiryDate || null,
        qualityGrade: receiveForm.qualityGrade,
        freshnessLevel: receiveForm.freshnessLevel,
        storageLocation: receiveForm.storageLocation.trim() || null,
        inspectionNotes: receiveForm.inspectionNotes.trim() || null,
      });
      setReceiveModalOpen(false);
      setBanner('Stock batch received and inventory movement recorded.');
      await loadData();
    } catch (err) {
      setError(err?.message || 'Failed to receive stock.');
    } finally {
      setSubmitting(false);
    }
  };

  const executeAdjustment = async () => {
    if (!adjustTarget) return;
    setSubmitting(true);
    setError('');
    try {
      await inventoryService.adjustStock(scope, {
        batchId: adjustTarget.id,
        adjustmentType: adjustForm.adjustmentType,
        quantity: Number(adjustForm.quantity),
        reason: adjustForm.reason.trim(),
        remarks: adjustForm.remarks.trim() || null,
      });
      setConfirmAdjust(false);
      setAdjustTarget(null);
      setBanner('Stock adjusted cleanly and audit movement created.');
      await loadData();
    } catch (err) {
      setError(err?.message || 'Failed to adjust stock.');
    } finally {
      setSubmitting(false);
    }
  };

  const handleWastageSubmit = async (e) => {
    e.preventDefault();
    if (!wastageTarget) return;
    setSubmitting(true);
    setError('');
    try {
      await inventoryService.recordWastage(scope, {
        batchId: wastageTarget.id,
        wastedQuantity: Number(wastageForm.wastedQuantity),
        reason: wastageForm.reason,
        description: wastageForm.description.trim() || null,
        wastageDate: wastageForm.wastageDate || null,
      });
      setWastageTarget(null);
      setBanner('Wastage recorded and sellable batch stock updated.');
      await loadData();
    } catch (err) {
      setError(err?.message || 'Failed to record wastage.');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="space-y-5">
      {/* Header Controls */}
      <div className="flex flex-col gap-3 rounded-2xl border border-gray-100 bg-white p-4 shadow-sm lg:flex-row lg:items-center lg:justify-between">
        <div className="flex flex-wrap items-center gap-2">
          <button
            type="button"
            onClick={() => {
              setTab('summary');
              setPage(0);
            }}
            className={`rounded-xl px-3.5 py-2 text-xs font-semibold cursor-pointer ${
              tab === 'summary' ? 'bg-primary text-white' : 'bg-gray-100 text-dark'
            }`}
          >
            Product Stock Levels
          </button>
          <button
            type="button"
            onClick={() => {
              setTab('batches');
              setPage(0);
            }}
            className={`rounded-xl px-3.5 py-2 text-xs font-semibold cursor-pointer ${
              tab === 'batches' ? 'bg-primary text-white' : 'bg-gray-100 text-dark'
            }`}
          >
            Stock Batches (FEFO)
          </button>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <input
            type="search"
            value={search}
            onChange={(e) => {
              setSearch(e.target.value);
              setPage(0);
            }}
            placeholder="Search vegetable, SKU, or batch..."
            className="rounded-xl border border-gray-200 px-3 py-2 text-sm focus:border-primary focus:outline-none"
          />
          {tab === 'summary' && (
            <select
              value={stockFilter}
              onChange={(e) => {
                setStockFilter(e.target.value);
                setPage(0);
              }}
              className="rounded-xl border border-gray-200 px-3 py-2 text-sm"
            >
              <option value="">All Levels</option>
              <option value="LOW_STOCK">Low Stock</option>
              <option value="OUT_OF_STOCK">Out of Stock</option>
            </select>
          )}
          <Button variant="outline" size="sm" onClick={loadData}>
            <RefreshCw className="h-4 w-4" /> Refresh
          </Button>
          <Button
            variant="primary"
            size="sm"
            onClick={() => {
              setReceiveForm((prev) => ({
                ...prev,
                productId: allProductOptions[0]?.id ? String(allProductOptions[0].id) : '',
              }));
              setReceiveModalOpen(true);
            }}
          >
            <Plus className="h-4 w-4" /> Receive Stock
          </Button>
        </div>
      </div>

      {banner && (
        <div className="rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm font-medium text-emerald-800">
          {banner}
        </div>
      )}
      {error && <ErrorMessage message={error} onRetry={loadData} />}

      {loading ? (
        <LoadingSpinner label="Loading inventory..." />
      ) : tab === 'summary' ? (
        products.length === 0 ? (
          <EmptyState
            icon={Boxes}
            title="No inventory summaries found"
            description="Add a product or adjust filters to inspect stock."
          />
        ) : (
          <div className="overflow-x-auto rounded-2xl border border-gray-100 bg-white shadow-sm">
            <table className="min-w-full divide-y divide-gray-100 text-left text-sm">
              <thead className="bg-mint-bg/60 text-xs font-semibold uppercase tracking-wider text-muted">
                <tr>
                  <th className="px-4 py-3">Product</th>
                  <th className="px-4 py-3">SKU</th>
                  <th className="px-4 py-3">Available</th>
                  <th className="px-4 py-3">Reserved</th>
                  <th className="px-4 py-3">Sellable</th>
                  <th className="px-4 py-3">Threshold</th>
                  <th className="px-4 py-3">Batches</th>
                  <th className="px-4 py-3">Health</th>
                  <th className="px-4 py-3 text-right">Action</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-gray-100">
                {products.map((row) => (
                  <tr key={row.productId} className="hover:bg-surface/60">
                    <td className="px-4 py-3 font-semibold text-dark">{row.productName}</td>
                    <td className="px-4 py-3 font-mono text-xs text-muted">{row.sku}</td>
                    <td className="px-4 py-3">{formatQuantity(row.availableStock, row.baseUnit)}</td>
                    <td className="px-4 py-3">{formatQuantity(row.reservedStock, row.baseUnit)}</td>
                    <td className="px-4 py-3 font-bold text-primary">
                      {formatQuantity(row.sellableStock, row.baseUnit)}
                    </td>
                    <td className="px-4 py-3 text-xs text-muted">
                      {formatQuantity(row.lowStockThreshold, row.baseUnit)}
                    </td>
                    <td className="px-4 py-3 text-xs">
                      {row.activeBatchCount} active
                      {row.expiringSoonBatchCount > 0 && (
                        <span className="ml-1.5 rounded bg-amber-100 px-1.5 py-0.5 text-[10px] font-bold text-amber-800">
                          {row.expiringSoonBatchCount} expiring
                        </span>
                      )}
                    </td>
                    <td className="px-4 py-3">
                      <StockLevelBadge
                        sellableStock={row.sellableStock}
                        lowStock={row.lowStock}
                        outOfStock={row.outOfStock}
                      />
                    </td>
                    <td className="px-4 py-3 text-right">
                      <Button
                        size="sm"
                        variant="outline"
                        onClick={() => {
                          setReceiveForm((prev) => ({ ...prev, productId: String(row.productId) }));
                          setReceiveModalOpen(true);
                        }}
                      >
                        + Stock In
                      </Button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )
      ) : batches.length === 0 ? (
        <EmptyState
          icon={Boxes}
          title="No stock batches found"
          description="Receive a new vegetable batch to start FEFO tracking."
        />
      ) : (
        <div className="overflow-x-auto rounded-2xl border border-gray-100 bg-white shadow-sm">
          <table className="min-w-full divide-y divide-gray-100 text-left text-sm">
            <thead className="bg-mint-bg/60 text-xs font-semibold uppercase tracking-wider text-muted">
              <tr>
                <th className="px-4 py-3">Batch #</th>
                <th className="px-4 py-3">Product</th>
                <th className="px-4 py-3">Sellable / Received</th>
                <th className="px-4 py-3">Purchase Cost</th>
                <th className="px-4 py-3">Expiry</th>
                <th className="px-4 py-3">Location</th>
                <th className="px-4 py-3">Status</th>
                <th className="px-4 py-3 text-right">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-gray-100">
              {batches.map((b) => (
                <tr key={b.id} className="hover:bg-surface/60">
                  <td className="px-4 py-3 font-mono text-xs font-semibold text-dark">{b.batchNumber}</td>
                  <td className="px-4 py-3">
                    <div className="font-semibold text-dark">{b.productName}</div>
                    <div className="text-xs text-muted">{b.productSku}</div>
                  </td>
                  <td className="px-4 py-3">
                    <span className="font-bold text-primary">
                      {formatQuantity(b.sellableQuantity, b.unitOfMeasure)}
                    </span>
                    <span className="text-xs text-muted">
                      {' '}
                      / {formatQuantity(b.receivedQuantity, b.unitOfMeasure)}
                    </span>
                  </td>
                  <td className="px-4 py-3 text-xs font-semibold">
                    {b.purchasePrice != null ? formatCurrency(b.purchasePrice) : 'Restricted'}
                  </td>
                  <td className="px-4 py-3 text-xs text-dark">{b.expiryDate || 'No expiry set'}</td>
                  <td className="px-4 py-3 text-xs text-muted">{b.storageLocation || '-'}</td>
                  <td className="px-4 py-3">
                    <BatchStatusBadge status={b.batchStatus} />
                  </td>
                  <td className="px-4 py-3">
                    <div className="flex items-center justify-end gap-1.5">
                      {b.batchStatus !== 'EXPIRED' && Number(b.sellableQuantity) >= 0 && (
                        <button
                          type="button"
                          onClick={() => {
                            setAdjustTarget(b);
                            setAdjustForm({
                              adjustmentType: 'ADJUSTMENT_IN',
                              quantity: '',
                              reason: '',
                              remarks: '',
                            });
                          }}
                          title="Adjust Batch Stock"
                          className="rounded-lg border border-gray-200 px-2 py-1 text-xs font-semibold text-dark hover:bg-mint-bg cursor-pointer"
                        >
                          <ArrowDownUp className="inline h-3.5 w-3.5 mr-1" />
                          Adjust
                        </button>
                      )}
                      {b.batchStatus !== 'EXPIRED' && Number(b.sellableQuantity) > 0 && (
                        <button
                          type="button"
                          onClick={() => {
                            setWastageTarget(b);
                            setWastageForm({
                              wastedQuantity: '',
                              reason: 'SPOILED',
                              description: '',
                              wastageDate: new Date().toISOString().slice(0, 10),
                            });
                          }}
                          title="Record Wastage"
                          className="rounded-lg border border-red-200 px-2 py-1 text-xs font-semibold text-danger hover:bg-red-50 cursor-pointer"
                        >
                          <Trash2 className="inline h-3.5 w-3.5 mr-1" />
                          Wastage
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

      <Pagination currentPage={page} totalPages={totalPages} onPageChange={setPage} />

      {/* Receive Stock Modal */}
      <Modal
        open={receiveModalOpen}
        onClose={() => setReceiveModalOpen(false)}
        title="Receive Vegetable Stock Batch"
        size="lg"
      >
        <form onSubmit={handleReceiveSubmit} className="space-y-4 text-sm">
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
            <div className="sm:col-span-2">
              <label className="mb-1 block text-xs font-semibold text-dark">Product *</label>
              <select
                required
                value={receiveForm.productId}
                onChange={(e) => setReceiveForm({ ...receiveForm, productId: e.target.value })}
                className="w-full rounded-xl border border-gray-200 px-3 py-2"
              >
                <option value="">Select product</option>
                {allProductOptions.map((p) => (
                  <option key={p.id} value={p.id}>
                    {p.name} ({p.sku}) — Current: {p.sellableStock} {p.baseUnit}
                  </option>
                ))}
              </select>
            </div>

            <div>
              <label className="mb-1 block text-xs font-semibold text-dark">Received Quantity *</label>
              <input
                type="number"
                step="0.001"
                min="0.001"
                required
                value={receiveForm.quantity}
                onChange={(e) => setReceiveForm({ ...receiveForm, quantity: e.target.value })}
                className="w-full rounded-xl border border-gray-200 px-3 py-2"
              />
            </div>

            <div>
              <label className="mb-1 block text-xs font-semibold text-dark">Purchase Cost / Unit (₹) *</label>
              <input
                type="number"
                step="0.01"
                min="0"
                required
                value={receiveForm.purchaseCostPerUnit}
                onChange={(e) =>
                  setReceiveForm({ ...receiveForm, purchaseCostPerUnit: e.target.value })
                }
                className="w-full rounded-xl border border-gray-200 px-3 py-2"
              />
            </div>

            <div>
              <label className="mb-1 block text-xs font-semibold text-dark">Batch Number</label>
              <input
                type="text"
                value={receiveForm.batchNumber}
                onChange={(e) => setReceiveForm({ ...receiveForm, batchNumber: e.target.value })}
                placeholder="Auto-generated if blank"
                className="w-full rounded-xl border border-gray-200 px-3 py-2"
              />
            </div>

            <div>
              <label className="mb-1 block text-xs font-semibold text-dark">Storage Location</label>
              <input
                type="text"
                value={receiveForm.storageLocation}
                onChange={(e) => setReceiveForm({ ...receiveForm, storageLocation: e.target.value })}
                placeholder="e.g., Cold Storage Bay 3"
                className="w-full rounded-xl border border-gray-200 px-3 py-2"
              />
            </div>

            <div>
              <label className="mb-1 block text-xs font-semibold text-dark">Harvest Date</label>
              <input
                type="date"
                value={receiveForm.harvestDate}
                onChange={(e) => setReceiveForm({ ...receiveForm, harvestDate: e.target.value })}
                className="w-full rounded-xl border border-gray-200 px-3 py-2"
              />
            </div>

            <div>
              <label className="mb-1 block text-xs font-semibold text-dark">Expiry / Best-Before Date</label>
              <input
                type="date"
                value={receiveForm.expiryDate}
                onChange={(e) => setReceiveForm({ ...receiveForm, expiryDate: e.target.value })}
                className="w-full rounded-xl border border-gray-200 px-3 py-2"
              />
            </div>

            <div>
              <label className="mb-1 block text-xs font-semibold text-dark">Quality Grade</label>
              <select
                value={receiveForm.qualityGrade}
                onChange={(e) => setReceiveForm({ ...receiveForm, qualityGrade: e.target.value })}
                className="w-full rounded-xl border border-gray-200 px-3 py-2"
              >
                {QUALITY_GRADE_OPTIONS.map((o) => (
                  <option key={o.value} value={o.value}>
                    {o.label}
                  </option>
                ))}
              </select>
            </div>

            <div>
              <label className="mb-1 block text-xs font-semibold text-dark">Freshness</label>
              <select
                value={receiveForm.freshnessLevel}
                onChange={(e) => setReceiveForm({ ...receiveForm, freshnessLevel: e.target.value })}
                className="w-full rounded-xl border border-gray-200 px-3 py-2"
              >
                {FRESHNESS_OPTIONS.map((o) => (
                  <option key={o.value} value={o.value}>
                    {o.label}
                  </option>
                ))}
              </select>
            </div>
          </div>

          {selectedReceiveProduct && (
            <div className="rounded-xl bg-mint-bg/80 p-3 text-xs text-primary-dark">
              Current Stock: <strong>{selectedReceiveProduct.sellableStock} {formatUnitLabel(selectedReceiveProduct.baseUnit)}</strong> → Expected After Receive:{' '}
              <strong>{expectedStockAfterReceive} {formatUnitLabel(selectedReceiveProduct.baseUnit)}</strong>
            </div>
          )}

          <div className="flex justify-end gap-2">
            <Button type="button" variant="ghost" size="sm" onClick={() => setReceiveModalOpen(false)}>
              Cancel
            </Button>
            <Button type="submit" variant="primary" size="sm" loading={submitting}>
              Save Stock Batch
            </Button>
          </div>
        </form>
      </Modal>

      {/* Adjust Stock Modal */}
      <Modal
        open={Boolean(adjustTarget)}
        onClose={() => setAdjustTarget(null)}
        title={adjustTarget ? `Adjust Batch ${adjustTarget.batchNumber}` : 'Adjust Stock'}
      >
        {adjustTarget && (
          <div className="space-y-4 text-sm">
            <div className="rounded-xl bg-surface p-3 text-xs">
              Current batch sellable:{' '}
              <strong>{formatQuantity(adjustTarget.sellableQuantity, adjustTarget.unitOfMeasure)}</strong> →
              Expected after adjustment:{' '}
              <strong>{formatQuantity(expectedBatchAfterAdjust, adjustTarget.unitOfMeasure)}</strong>
            </div>

            <div>
              <label className="mb-1 block text-xs font-semibold text-dark">Adjustment Direction</label>
              <select
                value={adjustForm.adjustmentType}
                onChange={(e) => setAdjustForm({ ...adjustForm, adjustmentType: e.target.value })}
                className="w-full rounded-xl border border-gray-200 px-3 py-2"
              >
                <option value="ADJUSTMENT_IN">Adjustment In (+ Increase Stock)</option>
                <option value="ADJUSTMENT_OUT">Adjustment Out (- Decrease Stock)</option>
              </select>
            </div>

            <div>
              <label className="mb-1 block text-xs font-semibold text-dark">Quantity *</label>
              <input
                type="number"
                step="0.001"
                min="0.001"
                value={adjustForm.quantity}
                onChange={(e) => setAdjustForm({ ...adjustForm, quantity: e.target.value })}
                className="w-full rounded-xl border border-gray-200 px-3 py-2"
              />
            </div>

            <div>
              <label className="mb-1 block text-xs font-semibold text-dark">Mandatory Audit Reason *</label>
              <input
                type="text"
                value={adjustForm.reason}
                onChange={(e) => setAdjustForm({ ...adjustForm, reason: e.target.value })}
                placeholder="e.g., Physical mandi weigh-scale reconciliation"
                className="w-full rounded-xl border border-gray-200 px-3 py-2"
              />
            </div>

            <div className="flex justify-end gap-2">
              <Button variant="ghost" size="sm" onClick={() => setAdjustTarget(null)}>
                Cancel
              </Button>
              <Button
                variant="primary"
                size="sm"
                disabled={!adjustForm.quantity || !adjustForm.reason.trim()}
                onClick={() => setConfirmAdjust(true)}
              >
                Review &amp; Confirm
              </Button>
            </div>
          </div>
        )}
      </Modal>

      {/* Wastage Modal */}
      <Modal
        open={Boolean(wastageTarget)}
        onClose={() => setWastageTarget(null)}
        title={wastageTarget ? `Record Wastage: ${wastageTarget.productName}` : 'Record Wastage'}
      >
        {wastageTarget && (
          <form onSubmit={handleWastageSubmit} className="space-y-4 text-sm">
            <div className="rounded-xl bg-amber-50 p-3 text-xs text-amber-900">
              Batch <strong>{wastageTarget.batchNumber}</strong> — Max eligible sellable:{' '}
              <strong>{formatQuantity(wastageTarget.sellableQuantity, wastageTarget.unitOfMeasure)}</strong>
            </div>

            <div>
              <label className="mb-1 block text-xs font-semibold text-dark">Wasted Quantity *</label>
              <input
                type="number"
                step="0.001"
                min="0.001"
                max={wastageTarget.sellableQuantity}
                required
                value={wastageForm.wastedQuantity}
                onChange={(e) => setWastageForm({ ...wastageForm, wastedQuantity: e.target.value })}
                className="w-full rounded-xl border border-gray-200 px-3 py-2"
              />
            </div>

            <div>
              <label className="mb-1 block text-xs font-semibold text-dark">Wastage Reason *</label>
              <select
                value={wastageForm.reason}
                onChange={(e) => setWastageForm({ ...wastageForm, reason: e.target.value })}
                className="w-full rounded-xl border border-gray-200 px-3 py-2"
              >
                {WASTAGE_REASON_OPTIONS.map((w) => (
                  <option key={w.value} value={w.value}>
                    {w.label}
                  </option>
                ))}
              </select>
            </div>

            <div>
              <label className="mb-1 block text-xs font-semibold text-dark">Description / Inspection Notes</label>
              <textarea
                rows={2}
                value={wastageForm.description}
                onChange={(e) => setWastageForm({ ...wastageForm, description: e.target.value })}
                className="w-full rounded-xl border border-gray-200 px-3 py-2"
              />
            </div>

            <div className="flex justify-end gap-2">
              <Button type="button" variant="ghost" size="sm" onClick={() => setWastageTarget(null)}>
                Cancel
              </Button>
              <Button type="submit" variant="danger" size="sm" loading={submitting}>
                Record Wastage
              </Button>
            </div>
          </form>
        )}
      </Modal>

      <ConfirmDialog
        open={confirmAdjust}
        title="Confirm Stock Adjustment"
        message={`Apply ${adjustForm.adjustmentType} of ${adjustForm.quantity} ${adjustTarget?.unitOfMeasure || ''} to batch ${adjustTarget?.batchNumber || ''}?`}
        onCancel={() => setConfirmAdjust(false)}
        onConfirm={executeAdjustment}
        loading={submitting}
      />
    </div>
  );
}
