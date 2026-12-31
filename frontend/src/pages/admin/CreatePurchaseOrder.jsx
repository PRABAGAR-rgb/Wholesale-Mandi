import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { ArrowLeft, Plus, Trash2 } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { getNavConfigForRoles } from '../../components/dashboard/dashboardNavConfig';
import Button from '../../components/common/Button';
import ErrorMessage from '../../components/common/ErrorMessage';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import { useAuth } from '../../hooks/useAuth';
import { inventoryService } from '../../services/inventoryService';
import { erpService } from '../../services/erpService';
import { ROUTES } from '../../constants/routes';
import { formatCurrency } from '../../utils/currencyFormatter';

const EMPTY_ITEM = {
  productId: '',
  orderedQuantity: '100',
  purchasingUnit: 'KG',
  unitPurchasePrice: '20',
  qualityGrade: 'GRADE_A',
  taxAmount: '0',
};

export default function CreatePurchaseOrder() {
  const navigate = useNavigate();
  const { roles, permissions } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles, permissions);

  const [suppliers, setSuppliers] = useState([]);
  const [products, setProducts] = useState([]);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');

  const [supplierId, setSupplierId] = useState('');
  const [purchaseDate, setPurchaseDate] = useState(() => new Date().toISOString().slice(0, 10));
  const [expectedDeliveryDate, setExpectedDeliveryDate] = useState('');
  const [discountAmount, setDiscountAmount] = useState('0');
  const [transportationCharges, setTransportationCharges] = useState('0');
  const [loadingCharges, setLoadingCharges] = useState('0');
  const [unloadingCharges, setUnloadingCharges] = useState('0');
  const [otherExpenses, setOtherExpenses] = useState('0');
  const [notes, setNotes] = useState('');
  const [submitImmediately, setSubmitImmediately] = useState(true);
  const [items, setItems] = useState([{ ...EMPTY_ITEM }]);

  useEffect(() => {
    let active = true;
    Promise.all([
      inventoryService.listApprovedSuppliers(),
      inventoryService.listManagedProducts('admin', { size: 100 }),
    ])
      .then(([supRes, prodRes]) => {
        if (!active) return;
        const supList = Array.isArray(supRes) ? supRes : supRes?.content || [];
        const prodList = prodRes?.content || [];
        setSuppliers(supList);
        setProducts(prodList);
        if (supList[0]?.id) setSupplierId(String(supList[0].id));
        if (prodList[0]?.id) {
          setItems([{ ...EMPTY_ITEM, productId: String(prodList[0].id), purchasingUnit: prodList[0].baseUnit || 'KG' }]);
        }
      })
      .catch((err) => {
        if (active) setError(err?.message || 'Unable to load suppliers and products.');
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, []);

  const updateItem = (idx, key, val) => {
    setItems((prev) =>
      prev.map((row, i) => {
        if (i !== idx) return row;
        const next = { ...row, [key]: val };
        if (key === 'productId') {
          const matched = products.find((p) => String(p.id) === String(val));
          if (matched?.baseUnit) next.purchasingUnit = matched.baseUnit;
        }
        return next;
      })
    );
  };

  const subtotal = items.reduce(
    (sum, it) => sum + Number(it.orderedQuantity || 0) * Number(it.unitPurchasePrice || 0),
    0
  );
  const totalTaxes = items.reduce((sum, it) => sum + Number(it.taxAmount || 0), 0);
  const charges =
    Number(transportationCharges || 0) +
    Number(loadingCharges || 0) +
    Number(unloadingCharges || 0) +
    Number(otherExpenses || 0);
  const estimatedGrandTotal = Math.max(0, subtotal - Number(discountAmount || 0) + charges + totalTaxes);

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    if (!supplierId) {
      setError('Please select a supplier.');
      return;
    }
    setSaving(true);
    try {
      const created = await erpService.createPurchase({
        supplierId: Number(supplierId),
        purchaseDate: purchaseDate || null,
        expectedDeliveryDate: expectedDeliveryDate || null,
        discountAmount: Number(discountAmount || 0),
        transportationCharges: Number(transportationCharges || 0),
        loadingCharges: Number(loadingCharges || 0),
        unloadingCharges: Number(unloadingCharges || 0),
        otherExpenses: Number(otherExpenses || 0),
        notes: notes.trim() || null,
        submitImmediately,
        items: items.map((it) => ({
          productId: Number(it.productId),
          orderedQuantity: Number(it.orderedQuantity),
          purchasingUnit: it.purchasingUnit,
          unitPurchasePrice: Number(it.unitPurchasePrice),
          qualityGrade: it.qualityGrade,
          taxAmount: Number(it.taxAmount || 0),
        })),
      });
      navigate(`/admin/purchases/${created.id}`);
    } catch (err) {
      setError(err?.message || 'Unable to create purchase order.');
    } finally {
      setSaving(false);
    }
  };

  return (
    <DashboardLayout
      title="Create Purchase Order"
      roleLabel={roleLabel}
      breadcrumbs={[
        { label: 'Purchase Orders', to: ROUTES.ADMIN_PURCHASES },
        { label: 'New Purchase Order' },
      ]}
      navItems={navItems}
    >
      {loading ? (
        <LoadingSpinner label="Loading suppliers and vegetable products..." />
      ) : (
        <form onSubmit={handleSubmit} className="space-y-6">
          <div>
            <Button to={ROUTES.ADMIN_PURCHASES} variant="ghost" size="sm">
              <ArrowLeft className="h-4 w-4" /> Back to Purchase Orders
            </Button>
          </div>

          {error && <ErrorMessage message={error} />}

          <div className="rounded-2xl border border-gray-200 bg-white p-6 shadow-xs space-y-4">
            <h2 className="font-display text-lg font-bold text-dark">1. Supplier &amp; Schedule</h2>
            <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
              <div>
                <label className="block text-xs font-semibold text-dark">Supplier *</label>
                <select
                  value={supplierId}
                  onChange={(e) => setSupplierId(e.target.value)}
                  className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
                  required
                >
                  <option value="">Select Supplier</option>
                  {suppliers.map((s) => (
                    <option key={s.id} value={s.id}>
                      {s.fullName} {s.supplierName ? `(${s.supplierName})` : ''}
                    </option>
                  ))}
                </select>
              </div>
              <div>
                <label className="block text-xs font-semibold text-dark">Purchase Date</label>
                <input
                  type="date"
                  value={purchaseDate}
                  onChange={(e) => setPurchaseDate(e.target.value)}
                  className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
                />
              </div>
              <div>
                <label className="block text-xs font-semibold text-dark">Expected Delivery Date</label>
                <input
                  type="date"
                  value={expectedDeliveryDate}
                  onChange={(e) => setExpectedDeliveryDate(e.target.value)}
                  className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
                />
              </div>
            </div>
          </div>

          <div className="rounded-2xl border border-gray-200 bg-white p-6 shadow-xs space-y-4">
            <div className="flex items-center justify-between">
              <h2 className="font-display text-lg font-bold text-dark">2. Vegetable Line Items</h2>
              <Button
                type="button"
                variant="outline"
                size="sm"
                onClick={() =>
                  setItems((prev) => [
                    ...prev,
                    {
                      ...EMPTY_ITEM,
                      productId: products[0]?.id ? String(products[0].id) : '',
                      purchasingUnit: products[0]?.baseUnit || 'KG',
                    },
                  ])
                }
              >
                <Plus className="h-4 w-4" /> Add Item
              </Button>
            </div>

            <div className="space-y-3">
              {items.map((item, idx) => (
                <div
                  key={idx}
                  className="grid grid-cols-1 gap-3 rounded-xl border border-gray-200 bg-surface/50 p-3 sm:grid-cols-7"
                >
                  <div className="sm:col-span-2">
                    <label className="block text-[11px] font-semibold text-muted">Vegetable</label>
                    <select
                      value={item.productId}
                      onChange={(e) => updateItem(idx, 'productId', e.target.value)}
                      className="mt-1 w-full rounded-lg border border-gray-200 bg-white px-2.5 py-1.5 text-sm"
                      required
                    >
                      <option value="">Select Product</option>
                      {products.map((p) => (
                        <option key={p.id} value={p.id}>
                          {p.name} ({p.sku})
                        </option>
                      ))}
                    </select>
                  </div>
                  <div>
                    <label className="block text-[11px] font-semibold text-muted">Qty</label>
                    <input
                      type="number"
                      step="0.001"
                      min="0.001"
                      value={item.orderedQuantity}
                      onChange={(e) => updateItem(idx, 'orderedQuantity', e.target.value)}
                      className="mt-1 w-full rounded-lg border border-gray-200 bg-white px-2.5 py-1.5 text-sm"
                      required
                    />
                  </div>
                  <div>
                    <label className="block text-[11px] font-semibold text-muted">Unit</label>
                    <select
                      value={item.purchasingUnit}
                      onChange={(e) => updateItem(idx, 'purchasingUnit', e.target.value)}
                      className="mt-1 w-full rounded-lg border border-gray-200 bg-white px-2.5 py-1.5 text-sm"
                    >
                      <option value="KG">KG</option>
                      <option value="QUINTAL">QUINTAL</option>
                      <option value="TON">TON</option>
                      <option value="BAG">BAG</option>
                      <option value="CRATE">CRATE</option>
                      <option value="BUNDLE">BUNDLE</option>
                      <option value="PIECE">PIECE</option>
                    </select>
                  </div>
                  <div>
                    <label className="block text-[11px] font-semibold text-muted">Unit Price (Rs.)</label>
                    <input
                      type="number"
                      step="0.01"
                      min="0"
                      value={item.unitPurchasePrice}
                      onChange={(e) => updateItem(idx, 'unitPurchasePrice', e.target.value)}
                      className="mt-1 w-full rounded-lg border border-gray-200 bg-white px-2.5 py-1.5 text-sm"
                      required
                    />
                  </div>
                  <div>
                    <label className="block text-[11px] font-semibold text-muted">Quality</label>
                    <select
                      value={item.qualityGrade}
                      onChange={(e) => updateItem(idx, 'qualityGrade', e.target.value)}
                      className="mt-1 w-full rounded-lg border border-gray-200 bg-white px-2.5 py-1.5 text-sm"
                    >
                      <option value="PREMIUM">PREMIUM</option>
                      <option value="GRADE_A">GRADE A</option>
                      <option value="GRADE_B">GRADE B</option>
                      <option value="STANDARD">STANDARD</option>
                    </select>
                  </div>
                  <div className="flex items-end justify-between gap-2">
                    <div className="text-xs font-bold text-dark">
                      {formatCurrency(Number(item.orderedQuantity || 0) * Number(item.unitPurchasePrice || 0))}
                    </div>
                    {items.length > 1 && (
                      <button
                        type="button"
                        onClick={() => setItems((prev) => prev.filter((_, i) => i !== idx))}
                        className="rounded-lg p-1.5 text-danger hover:bg-red-50"
                        aria-label="Remove item"
                      >
                        <Trash2 className="h-4 w-4" />
                      </button>
                    )}
                  </div>
                </div>
              ))}
            </div>
          </div>

          <div className="rounded-2xl border border-gray-200 bg-white p-6 shadow-xs space-y-4">
            <h2 className="font-display text-lg font-bold text-dark">3. Procurement Charges &amp; Notes</h2>
            <div className="grid grid-cols-1 gap-4 sm:grid-cols-5">
              <div>
                <label className="block text-xs font-semibold text-dark">Transportation</label>
                <input
                  type="number"
                  step="0.01"
                  min="0"
                  value={transportationCharges}
                  onChange={(e) => setTransportationCharges(e.target.value)}
                  className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
                />
              </div>
              <div>
                <label className="block text-xs font-semibold text-dark">Loading Charges</label>
                <input
                  type="number"
                  step="0.01"
                  min="0"
                  value={loadingCharges}
                  onChange={(e) => setLoadingCharges(e.target.value)}
                  className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
                />
              </div>
              <div>
                <label className="block text-xs font-semibold text-dark">Unloading Charges</label>
                <input
                  type="number"
                  step="0.01"
                  min="0"
                  value={unloadingCharges}
                  onChange={(e) => setUnloadingCharges(e.target.value)}
                  className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
                />
              </div>
              <div>
                <label className="block text-xs font-semibold text-dark">Other Expenses</label>
                <input
                  type="number"
                  step="0.01"
                  min="0"
                  value={otherExpenses}
                  onChange={(e) => setOtherExpenses(e.target.value)}
                  className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
                />
              </div>
              <div>
                <label className="block text-xs font-semibold text-dark">Discount</label>
                <input
                  type="number"
                  step="0.01"
                  min="0"
                  value={discountAmount}
                  onChange={(e) => setDiscountAmount(e.target.value)}
                  className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
                />
              </div>
            </div>

            <div>
              <label className="block text-xs font-semibold text-dark">Purchase Notes</label>
              <textarea
                rows={2}
                value={notes}
                onChange={(e) => setNotes(e.target.value)}
                placeholder="Mandi lot instructions, grading standards, cold-chain notes..."
                className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
              />
            </div>

            <div className="flex flex-wrap items-center justify-between gap-4 border-t border-gray-200 pt-4">
              <label className="inline-flex items-center gap-2 text-sm font-medium text-dark">
                <input
                  type="checkbox"
                  checked={submitImmediately}
                  onChange={(e) => setSubmitImmediately(e.target.checked)}
                  className="h-4 w-4 rounded border-gray-300 text-primary"
                />
                Submit immediately for approval
              </label>

              <div className="flex items-center gap-4">
                <div className="text-right">
                  <p className="text-xs text-muted">Estimated Grand Total (reverified server-side)</p>
                  <p className="font-display text-xl font-bold text-primary">
                    {formatCurrency(estimatedGrandTotal)}
                  </p>
                </div>
                <Button type="submit" variant="primary" disabled={saving}>
                  {saving ? 'Saving...' : submitImmediately ? 'Create & Submit PO' : 'Save Draft PO'}
                </Button>
              </div>
            </div>
          </div>
        </form>
      )}
    </DashboardLayout>
  );
}
