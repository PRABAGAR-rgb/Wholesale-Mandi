import { useCallback, useEffect, useState } from 'react';
import { Calculator, Plus, Save, Trash2 } from 'lucide-react';
import Button from '../common/Button';
import ErrorMessage from '../common/ErrorMessage';
import LoadingSpinner from '../common/LoadingSpinner';
import { inventoryService } from '../../services/inventoryService';
import { pricingService } from '../../services/pricingService';
import { previewWholesalePrice } from '../../services/productService';
import { formatCurrency, formatUnitLabel } from '../../utils/currencyFormatter';

export default function BulkPricingManagerView({ scope = 'admin' }) {
  const [products, setProducts] = useState([]);
  const [selectedId, setSelectedId] = useState('');
  const [tiers, setTiers] = useState([]);
  const [previewQty, setPreviewQty] = useState('');
  const [previewResult, setPreviewResult] = useState(null);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');
  const [banner, setBanner] = useState('');

  const selectedProduct = products.find((p) => String(p.id) === String(selectedId));

  const loadProducts = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = await inventoryService.listManagedProducts(scope, { size: 100 });
      const list = data?.content || [];
      setProducts(list);
      if (list.length > 0 && !selectedId) {
        setSelectedId(String(list[0].id));
        setPreviewQty(String(list[0].minimumOrderQuantity || 10));
      }
    } catch (err) {
      setError(err?.message || 'Unable to load products.');
    } finally {
      setLoading(false);
    }
  }, [scope, selectedId]);

  useEffect(() => {
    loadProducts();
  }, [loadProducts]);

  useEffect(() => {
    if (!selectedId) return;
    let active = true;
    async function loadTiers() {
      try {
        const list = await pricingService.getBulkPricingTiers(scope, selectedId);
        if (!active) return;
        setTiers(
          (list || []).map((t) => ({
            minimumQuantity: String(t.minimumQuantity),
            maximumQuantity: t.maximumQuantity != null ? String(t.maximumQuantity) : '',
            pricePerUnit: String(t.pricePerUnit),
            active: t.active !== false,
          }))
        );
        setPreviewResult(null);
      } catch (err) {
        if (active) setError(err?.message || 'Unable to load tiers.');
      }
    }
    loadTiers();
    return () => {
      active = false;
    };
  }, [scope, selectedId]);

  const handleSaveTiers = async () => {
    if (!selectedId) return;
    setSaving(true);
    setError('');
    setBanner('');
    try {
      const payload = tiers.map((t) => ({
        minimumQuantity: Number(t.minimumQuantity),
        maximumQuantity: t.maximumQuantity ? Number(t.maximumQuantity) : null,
        pricePerUnit: Number(t.pricePerUnit),
        active: t.active !== false,
      }));
      const saved = await pricingService.replaceBulkPricingTiers(scope, selectedId, payload);
      setTiers(
        saved.map((t) => ({
          minimumQuantity: String(t.minimumQuantity),
          maximumQuantity: t.maximumQuantity != null ? String(t.maximumQuantity) : '',
          pricePerUnit: String(t.pricePerUnit),
          active: t.active !== false,
        }))
      );
      setBanner('Bulk pricing tiers validated and saved.');
    } catch (err) {
      setError(err?.message || 'Failed to save bulk pricing tiers.');
    } finally {
      setSaving(false);
    }
  };

  const handleRunPreview = async () => {
    if (!selectedProduct || !previewQty) return;
    setError('');
    try {
      const res = await previewWholesalePrice(selectedProduct.id, {
        quantity: Number(previewQty),
        unit: selectedProduct.baseUnit,
      });
      setPreviewResult(res);
    } catch (err) {
      setError(err?.message || 'Preview requires an active public product and valid wholesale quantity.');
      setPreviewResult(null);
    }
  };

  if (loading) {
    return <LoadingSpinner label="Loading wholesale pricing tier manager..." />;
  }

  return (
    <div className="space-y-5">
      <div className="rounded-2xl border border-gray-100 bg-white p-5 shadow-sm">
        <div className="flex flex-col gap-3 sm:flex-row sm:items-end sm:justify-between">
          <div className="flex-1">
            <label className="mb-1 block text-xs font-semibold text-dark">Select Product</label>
            <select
              value={selectedId}
              onChange={(e) => {
                setSelectedId(e.target.value);
                const found = products.find((p) => String(p.id) === e.target.value);
                if (found) setPreviewQty(String(found.minimumOrderQuantity || 10));
              }}
              className="w-full rounded-xl border border-gray-200 px-3 py-2.5 text-sm"
            >
              {products.map((p) => (
                <option key={p.id} value={p.id}>
                  {p.name} ({p.sku}) — Base: {formatCurrency(p.basePrice)}/{formatUnitLabel(p.baseUnit)}
                </option>
              ))}
            </select>
          </div>

          <div className="flex items-center gap-2">
            <Button
              variant="outline"
              size="sm"
              onClick={() =>
                setTiers((prev) => [
                  ...prev,
                  { minimumQuantity: '', maximumQuantity: '', pricePerUnit: '', active: true },
                ])
              }
            >
              <Plus className="h-4 w-4" /> Add Tier
            </Button>
            <Button variant="primary" size="sm" loading={saving} onClick={handleSaveTiers}>
              <Save className="h-4 w-4" /> Save Tiers
            </Button>
          </div>
        </div>
      </div>

      {banner && (
        <div className="rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm font-medium text-emerald-800">
          {banner}
        </div>
      )}
      {error && <ErrorMessage message={error} />}

      {selectedProduct && (
        <div className="grid grid-cols-1 gap-5 lg:grid-cols-12">
          <div className="space-y-3 rounded-2xl border border-gray-100 bg-white p-5 shadow-sm lg:col-span-8">
            <h3 className="font-display text-base font-bold text-dark">
              Quantity Tiers for {selectedProduct.name} (Base: {formatCurrency(selectedProduct.basePrice)}/{formatUnitLabel(selectedProduct.baseUnit)})
            </h3>
            {tiers.length === 0 ? (
              <p className="text-sm text-muted">
                No bulk pricing tiers configured. Add non-overlapping quantity slabs above.
              </p>
            ) : (
              <div className="space-y-2.5">
                {tiers.map((tier, idx) => {
                  const savingsPerUnit =
                    Number(selectedProduct.basePrice) - Number(tier.pricePerUnit || 0);
                  return (
                    <div
                      key={idx}
                      className="grid grid-cols-1 gap-2 rounded-xl border border-gray-100 bg-surface p-3 sm:grid-cols-5 sm:items-center"
                    >
                      <input
                        type="number"
                        step="0.001"
                        placeholder="Min Qty"
                        value={tier.minimumQuantity}
                        onChange={(e) =>
                          setTiers((prev) =>
                            prev.map((t, i) => (i === idx ? { ...t, minimumQuantity: e.target.value } : t))
                          )
                        }
                        className="rounded-xl border border-gray-200 bg-white px-2.5 py-2 text-sm"
                      />
                      <input
                        type="number"
                        step="0.001"
                        placeholder="Max Qty (blank = ∞)"
                        value={tier.maximumQuantity}
                        onChange={(e) =>
                          setTiers((prev) =>
                            prev.map((t, i) => (i === idx ? { ...t, maximumQuantity: e.target.value } : t))
                          )
                        }
                        className="rounded-xl border border-gray-200 bg-white px-2.5 py-2 text-sm"
                      />
                      <input
                        type="number"
                        step="0.01"
                        placeholder="Price / Unit (₹)"
                        value={tier.pricePerUnit}
                        onChange={(e) =>
                          setTiers((prev) =>
                            prev.map((t, i) => (i === idx ? { ...t, pricePerUnit: e.target.value } : t))
                          )
                        }
                        className="rounded-xl border border-gray-200 bg-white px-2.5 py-2 text-sm"
                      />
                      <div className="text-xs font-semibold text-emerald-700">
                        {savingsPerUnit > 0 ? `Save ₹${savingsPerUnit.toFixed(2)}/unit` : 'Standard'}
                      </div>
                      <button
                        type="button"
                        onClick={() => setTiers((prev) => prev.filter((_, i) => i !== idx))}
                        className="inline-flex items-center gap-1 text-xs font-semibold text-danger cursor-pointer"
                      >
                        <Trash2 className="h-3.5 w-3.5" /> Remove
                      </button>
                    </div>
                  );
                })}
              </div>
            )}
          </div>

          {/* Authoritative Backend Price Preview Box */}
          <div className="space-y-4 rounded-2xl border border-emerald-100 bg-mint-bg/60 p-5 shadow-sm lg:col-span-4">
            <h4 className="flex items-center gap-2 font-display text-sm font-bold text-primary-dark">
              <Calculator className="h-4 w-4" /> Backend Price Preview
            </h4>
            <p className="text-xs text-muted">
              Verify server-side tier matching (`POST /api/v1/products/{selectedProduct.id}/price-preview`).
            </p>
            <div className="flex items-center gap-2">
              <input
                type="number"
                step={selectedProduct.quantityIncrement || 1}
                min={selectedProduct.minimumOrderQuantity || 1}
                value={previewQty}
                onChange={(e) => setPreviewQty(e.target.value)}
                className="flex-1 rounded-xl border border-gray-200 bg-white px-3 py-2 text-sm"
              />
              <Button size="sm" variant="primary" onClick={handleRunPreview}>
                Calculate
              </Button>
            </div>
            {previewResult && (
              <div className="space-y-1.5 rounded-xl bg-white p-3 text-xs">
                <div className="flex justify-between">
                  <span className="text-muted">Applied Unit Price:</span>
                  <strong className="text-primary">{formatCurrency(previewResult.appliedUnitPrice)}</strong>
                </div>
                <div className="flex justify-between">
                  <span className="text-muted">Total Price:</span>
                  <strong className="text-dark">{formatCurrency(previewResult.totalPrice)}</strong>
                </div>
                <div className="flex justify-between text-emerald-700">
                  <span>Wholesale Savings:</span>
                  <strong>{formatCurrency(previewResult.savings)}</strong>
                </div>
                <div className="flex justify-between">
                  <span className="text-muted">Stock Sufficient:</span>
                  <strong>{previewResult.available ? 'Yes' : 'Insufficient'}</strong>
                </div>
              </div>
            )}
          </div>
        </div>
      )}
    </div>
  );
}
