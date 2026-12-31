import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { Plus, Send, Trash2 } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { CUSTOMER_NAV } from '../../components/dashboard/dashboardNavConfig';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import Button from '../../components/common/Button';
import { getProducts } from '../../services/productService';
import { erpService } from '../../services/erpService';
import { ROUTES } from '../../constants/routes';

const EMPTY_ROW = { productId: '', requestedQuantity: '50', unit: 'KG', targetUnitPrice: '', notes: '' };

export default function RequestQuotation() {
  const navigate = useNavigate();
  const [products, setProducts] = useState([]);
  const [preferredDeliveryDate, setPreferredDeliveryDate] = useState('');
  const [customerNotes, setCustomerNotes] = useState('');
  const [items, setItems] = useState([{ ...EMPTY_ROW }]);
  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');

  useEffect(() => {
    getProducts({ page: 0, size: 100 })
      .then((res) => {
        const list = res?.content || [];
        setProducts(list);
        if (list[0]?.id) {
          setItems([{ ...EMPTY_ROW, productId: String(list[0].id), unit: list[0].baseUnit || 'KG' }]);
        }
      })
      .catch((err) => setError(err?.message || 'Unable to load wholesale catalog.'))
      .finally(() => setLoading(false));
  }, []);

  const updateRow = (idx, key, val) => {
    setItems((prev) =>
      prev.map((row, i) => {
        if (i !== idx) return row;
        const next = { ...row, [key]: val };
        if (key === 'productId') {
          const matched = products.find((p) => String(p.id) === String(val));
          if (matched?.baseUnit) next.unit = matched.baseUnit;
        }
        return next;
      })
    );
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setSubmitting(true);
    try {
      await erpService.createQuotation({
        preferredDeliveryDate: preferredDeliveryDate || null,
        customerNotes: customerNotes.trim() || null,
        items: items.map((it) => ({
          productId: Number(it.productId),
          requestedQuantity: Number(it.requestedQuantity),
          unit: it.unit,
          targetUnitPrice: it.targetUnitPrice ? Number(it.targetUnitPrice) : null,
          notes: it.notes.trim() || null,
        })),
      });
      navigate(ROUTES.CUSTOMER_QUOTATIONS);
    } catch (err) {
      setError(err?.message || 'Failed to submit bulk quotation request.');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <DashboardLayout
      title="Request Bulk Wholesale Quotation"
      roleLabel="Wholesale Buyer"
      breadcrumbs={[{ label: 'Customer', to: ROUTES.CUSTOMER_DASHBOARD }, { label: 'Request Quotation' }]}
      navItems={CUSTOMER_NAV}
    >
      {loading ? (
        <LoadingSpinner label="Loading wholesale vegetables..." />
      ) : (
        <form onSubmit={handleSubmit} className="space-y-6">
          {error && <ErrorMessage message={error} />}

          <div className="rounded-2xl border border-gray-200 bg-white p-6 shadow-xs space-y-4">
            <h2 className="font-display text-lg font-bold text-dark">1. Delivery Preference &amp; Requirements</h2>
            <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
              <div>
                <label className="block text-xs font-semibold text-dark">Preferred Delivery Date</label>
                <input
                  type="date"
                  value={preferredDeliveryDate}
                  onChange={(e) => setPreferredDeliveryDate(e.target.value)}
                  className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
                />
              </div>
              <div>
                <label className="block text-xs font-semibold text-dark">Requirement / Packaging Notes</label>
                <input
                  type="text"
                  value={customerNotes}
                  onChange={(e) => setCustomerNotes(e.target.value)}
                  placeholder="Hotel / caterer event requirement, grading or crate notes..."
                  className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
                />
              </div>
            </div>
          </div>

          <div className="rounded-2xl border border-gray-200 bg-white p-6 shadow-xs space-y-4">
            <div className="flex items-center justify-between">
              <h2 className="font-display text-lg font-bold text-dark">2. Bulk Vegetable Quantities</h2>
              <Button
                type="button"
                variant="outline"
                size="sm"
                onClick={() =>
                  setItems((prev) => [
                    ...prev,
                    {
                      ...EMPTY_ROW,
                      productId: products[0]?.id ? String(products[0].id) : '',
                      unit: products[0]?.baseUnit || 'KG',
                    },
                  ])
                }
              >
                <Plus className="h-4 w-4" /> Add Vegetable
              </Button>
            </div>

            {items.map((item, idx) => (
              <div key={idx} className="grid grid-cols-1 gap-3 rounded-xl border border-gray-200 bg-surface/50 p-3 sm:grid-cols-5">
                <div className="sm:col-span-2">
                  <label className="block text-[11px] font-semibold text-muted">Vegetable</label>
                  <select
                    value={item.productId}
                    onChange={(e) => updateRow(idx, 'productId', e.target.value)}
                    required
                    className="mt-1 w-full rounded-lg border border-gray-200 bg-white px-2.5 py-1.5 text-sm"
                  >
                    <option value="">Select vegetable...</option>
                    {products.map((p) => (
                      <option key={p.id} value={p.id}>
                        {p.name} ({p.baseUnit})
                      </option>
                    ))}
                  </select>
                </div>
                <div>
                  <label className="block text-[11px] font-semibold text-muted">Quantity</label>
                  <input
                    type="number"
                    step="0.001"
                    min="0.001"
                    required
                    value={item.requestedQuantity}
                    onChange={(e) => updateRow(idx, 'requestedQuantity', e.target.value)}
                    className="mt-1 w-full rounded-lg border border-gray-200 bg-white px-2.5 py-1.5 text-sm"
                  />
                </div>
                <div>
                  <label className="block text-[11px] font-semibold text-muted">Target Price (Optional)</label>
                  <input
                    type="number"
                    step="0.01"
                    min="0"
                    value={item.targetUnitPrice}
                    onChange={(e) => updateRow(idx, 'targetUnitPrice', e.target.value)}
                    placeholder="Rs. per unit"
                    className="mt-1 w-full rounded-lg border border-gray-200 bg-white px-2.5 py-1.5 text-sm"
                  />
                </div>
                <div className="flex items-end justify-end">
                  {items.length > 1 && (
                    <button
                      type="button"
                      onClick={() => setItems((prev) => prev.filter((_, i) => i !== idx))}
                      className="rounded-lg p-2 text-danger hover:bg-red-50"
                      aria-label="Remove item"
                    >
                      <Trash2 className="h-4 w-4" />
                    </button>
                  )}
                </div>
              </div>
            ))}

            <Button type="submit" disabled={submitting}>
              <Send className="h-4 w-4" /> {submitting ? 'Submitting RFQ...' : 'Submit Quotation Request'}
            </Button>
          </div>
        </form>
      )}
    </DashboardLayout>
  );
}
