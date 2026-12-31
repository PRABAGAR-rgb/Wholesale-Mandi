import { useCallback, useEffect, useState } from 'react';
import { History, IndianRupee, RefreshCw, Save, TrendingDown, TrendingUp } from 'lucide-react';
import Button from '../common/Button';
import ErrorMessage from '../common/ErrorMessage';
import LoadingSpinner from '../common/LoadingSpinner';
import Modal from '../common/Modal';
import { inventoryService } from '../../services/inventoryService';
import { pricingService } from '../../services/pricingService';
import { formatCurrency, formatUnitLabel } from '../../utils/currencyFormatter';
import { FALLBACK_PRODUCT_IMAGE, getProductImageSrc, handleImageError } from '../../utils/imageFallback';

export default function DailyPriceManagementView({ scope = 'admin' }) {
  const isAdmin = scope === 'admin';
  const [products, setProducts] = useState([]);
  const [draftPrices, setDraftPrices] = useState({});
  const [reason, setReason] = useState('Daily Arun Wholesale Mandi price revision');
  const [search, setSearch] = useState('');
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');
  const [banner, setBanner] = useState('');

  const [historyModal, setHistoryModal] = useState(null);
  const [historyRows, setHistoryRows] = useState([]);

  const loadProducts = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = await inventoryService.listManagedProducts(scope, {
        search: search.trim() || undefined,
        size: 50,
      });
      const list = data?.content || [];
      setProducts(list);
      const initial = {};
      list.forEach((p) => {
        initial[p.id] = String(p.basePrice);
      });
      setDraftPrices(initial);
    } catch (err) {
      setError(err?.message || 'Unable to load product prices.');
    } finally {
      setLoading(false);
    }
  }, [scope, search]);

  useEffect(() => {
    loadProducts();
  }, [loadProducts]);

  const handleSaveSingle = async (product) => {
    const newVal = Number(draftPrices[product.id]);
    if (!Number.isFinite(newVal) || newVal <= 0) {
      setError('Price must be greater than zero.');
      return;
    }
    setSaving(true);
    setError('');
    setBanner('');
    try {
      await pricingService.updateProductPrice(scope, product.id, {
        newPrice: newVal,
        reason,
      });
      setBanner(`Updated price for ${product.name} to ₹${newVal.toFixed(2)}.`);
      await loadProducts();
    } catch (err) {
      setError(err?.message || 'Unable to update product price.');
    } finally {
      setSaving(false);
    }
  };

  const handleBulkSave = async () => {
    const changed = products
      .filter((p) => {
        const draft = Number(draftPrices[p.id]);
        return Number.isFinite(draft) && draft > 0 && Math.abs(draft - Number(p.basePrice)) >= 0.01;
      })
      .map((p) => ({
        productId: p.id,
        newPrice: Number(draftPrices[p.id]),
      }));

    if (changed.length === 0) {
      setBanner('No modified prices to save.');
      return;
    }

    setSaving(true);
    setError('');
    setBanner('');
    try {
      if (isAdmin) {
        await pricingService.bulkUpdateAdminPrices({ items: changed, reason });
      } else {
        for (const item of changed) {
          await pricingService.updateProductPrice('supplier', item.productId, {
            newPrice: item.newPrice,
            reason,
          });
        }
      }
      setBanner(`Saved ${changed.length} daily Arun Wholesale Mandi price update(s).`);
      await loadProducts();
    } catch (err) {
      setError(err?.message || 'Bulk price update failed.');
    } finally {
      setSaving(false);
    }
  };

  const openHistory = async (product) => {
    setHistoryModal(product);
    try {
      const res = await pricingService.getPriceHistory(scope, product.id, { size: 20 });
      setHistoryRows(res?.content || []);
    } catch {
      setHistoryRows([]);
    }
  };

  return (
    <div className="space-y-5">
      <div className="flex flex-col gap-3 rounded-2xl border border-gray-100 bg-white p-4 shadow-sm lg:flex-row lg:items-center lg:justify-between">
        <div className="flex flex-1 flex-wrap gap-3">
          <input
            type="search"
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            placeholder="Search vegetable or SKU..."
            className="min-w-[220px] rounded-xl border border-gray-200 px-3 py-2 text-sm focus:border-primary focus:outline-none"
          />
          <input
            type="text"
            value={reason}
            onChange={(e) => setReason(e.target.value)}
            placeholder="Price update reason (recorded in history)"
            className="min-w-[260px] flex-1 rounded-xl border border-gray-200 px-3 py-2 text-sm focus:border-primary focus:outline-none"
          />
        </div>
        <div className="flex items-center gap-2">
          <Button variant="outline" size="sm" onClick={loadProducts}>
            <RefreshCw className="h-4 w-4" /> Refresh
          </Button>
          <Button variant="primary" size="sm" loading={saving} onClick={handleBulkSave}>
            <Save className="h-4 w-4" /> Save Modified Prices
          </Button>
        </div>
      </div>

      {banner && (
        <div className="rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm font-medium text-emerald-800">
          {banner}
        </div>
      )}
      {error && <ErrorMessage message={error} onRetry={loadProducts} />}

      {loading ? (
        <LoadingSpinner label="Loading wholesale daily prices..." />
      ) : (
        <div className="overflow-x-auto rounded-2xl border border-gray-100 bg-white shadow-sm">
          <table className="min-w-full divide-y divide-gray-100 text-left text-sm">
            <thead className="bg-mint-bg/60 text-xs font-semibold uppercase tracking-wider text-muted">
              <tr>
                <th className="px-4 py-3">Vegetable</th>
                <th className="px-4 py-3">Current Price</th>
                <th className="px-4 py-3">Proposed Price (₹)</th>
                <th className="px-4 py-3">Difference</th>
                <th className="px-4 py-3 text-right">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-gray-100">
              {products.map((p) => {
                const primaryImg = p.images?.find((i) => i.primary)?.imageUrl || p.images?.[0]?.imageUrl;
                const draft = Number(draftPrices[p.id] ?? p.basePrice);
                const diff = Number.isFinite(draft) ? draft - Number(p.basePrice) : 0;

                return (
                  <tr key={p.id} className="hover:bg-surface/60">
                    <td className="px-4 py-3">
                      <div className="flex items-center gap-3">
                        <img
                          src={getProductImageSrc(primaryImg)}
                          alt={p.name}
                          onError={handleImageError(FALLBACK_PRODUCT_IMAGE)}
                          className="h-10 w-10 rounded-xl object-cover"
                        />
                        <div>
                          <div className="font-semibold text-dark">{p.name}</div>
                          <div className="font-mono text-xs text-muted">{p.sku}</div>
                        </div>
                      </div>
                    </td>
                    <td className="px-4 py-3 font-semibold text-dark">
                      {formatCurrency(p.basePrice)}/{formatUnitLabel(p.baseUnit)}
                    </td>
                    <td className="px-4 py-3">
                      <div className="flex items-center gap-1.5">
                        <IndianRupee className="h-3.5 w-3.5 text-muted" />
                        <input
                          type="number"
                          step="0.01"
                          min="0.01"
                          value={draftPrices[p.id] ?? ''}
                          onChange={(e) =>
                            setDraftPrices((prev) => ({ ...prev, [p.id]: e.target.value }))
                          }
                          className="w-28 rounded-xl border border-gray-200 px-2.5 py-1.5 text-sm font-semibold focus:border-primary focus:outline-none"
                        />
                      </div>
                    </td>
                    <td className="px-4 py-3">
                      {Math.abs(diff) < 0.01 ? (
                        <span className="text-xs text-muted">No change</span>
                      ) : diff > 0 ? (
                        <span className="inline-flex items-center gap-1 rounded-full bg-emerald-50 px-2.5 py-0.5 text-xs font-bold text-emerald-700">
                          <TrendingUp className="h-3.5 w-3.5" /> +{formatCurrency(diff)}
                        </span>
                      ) : (
                        <span className="inline-flex items-center gap-1 rounded-full bg-red-50 px-2.5 py-0.5 text-xs font-bold text-danger">
                          <TrendingDown className="h-3.5 w-3.5" /> {formatCurrency(diff)}
                        </span>
                      )}
                    </td>
                    <td className="px-4 py-3 text-right">
                      <div className="flex items-center justify-end gap-2">
                        <Button
                          size="sm"
                          variant="outline"
                          disabled={saving}
                          onClick={() => handleSaveSingle(p)}
                        >
                          Update
                        </Button>
                        <button
                          type="button"
                          onClick={() => openHistory(p)}
                          className="rounded-lg border border-gray-200 p-1.5 text-dark hover:bg-mint-bg cursor-pointer"
                          title="Price History"
                        >
                          <History className="h-4 w-4" />
                        </button>
                      </div>
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      )}

      <Modal
        open={Boolean(historyModal)}
        onClose={() => setHistoryModal(null)}
        title={historyModal ? `Price History: ${historyModal.name}` : 'Price History'}
      >
        {historyRows.length === 0 ? (
          <p className="text-sm text-muted">No historical price changes recorded yet.</p>
        ) : (
          <div className="space-y-2 text-xs">
            {historyRows.map((h) => (
              <div key={h.id} className="flex items-center justify-between rounded-xl border border-gray-100 p-3">
                <div>
                  <div className="font-semibold text-dark">
                    {formatCurrency(h.oldPrice)} → {formatCurrency(h.newPrice)}
                  </div>
                  <div className="text-muted">{h.reason || 'Daily price update'}</div>
                </div>
                <div className="text-right text-muted">
                  {h.effectiveAt ? new Date(h.effectiveAt).toLocaleString() : ''}
                </div>
              </div>
            ))}
          </div>
        )}
      </Modal>
    </div>
  );
}
