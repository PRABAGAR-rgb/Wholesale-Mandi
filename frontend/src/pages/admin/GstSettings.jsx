import { useCallback, useEffect, useState } from 'react';
import { Loader2, Save, ShieldCheck } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { ADMIN_NAV, SUPER_ADMIN_NAV } from '../../components/dashboard/dashboardNavConfig';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import { invoiceService } from '../../services/invoiceService';
import { getProducts } from '../../services/productService';
import { useAuth } from '../../hooks/useAuth';
import { ROLES } from '../../constants/roles';
import { ROUTES } from '../../constants/routes';

export default function GstSettings() {
  const { user } = useAuth();
  const isSuperAdmin = (user?.roles || []).includes(ROLES.SUPER_ADMIN);

  const [cfg, setCfg] = useState(null);
  const [products, setProducts] = useState([]);
  const [taxRateForm, setTaxRateForm] = useState({
    productId: '',
    hsnCode: '0709',
    taxClassification: 'EXEMPT',
    gstRate: '0.00',
  });
  const [productRates, setProductRates] = useState([]);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');
  const [feedback, setFeedback] = useState('');

  const loadSettings = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const [c, pRes] = await Promise.all([
        invoiceService.getTaxSettings(),
        getProducts({ page: 0, size: 100 }).catch(() => ({ content: [] })),
      ]);
      setCfg(c);
      setProducts(pRes?.content || []);
    } catch (err) {
      setError(err?.message || 'Unable to load GST configuration.');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadSettings();
  }, [loadSettings]);

  const handleProductChange = async (productId) => {
    setTaxRateForm((f) => ({ ...f, productId }));
    if (!productId) {
      setProductRates([]);
      return;
    }
    try {
      const rates = await invoiceService.getProductTaxRates(productId);
      setProductRates(rates || []);
    } catch {
      setProductRates([]);
    }
  };

  const handleSaveConfig = async (e) => {
    e.preventDefault();
    setSaving(true);
    setError('');
    setFeedback('');
    try {
      const updated = await invoiceService.updateTaxSettings({
        gstRegistered: cfg.gstRegistered,
        legalBusinessName: cfg.legalBusinessName,
        tradeName: cfg.tradeName,
        gstin: cfg.gstin || null,
        registeredAddress: cfg.registeredAddress,
        stateName: cfg.stateName,
        stateCode: cfg.stateCode,
        defaultPlaceOfSupply: cfg.defaultPlaceOfSupply,
        pricesTaxInclusive: cfg.pricesTaxInclusive,
        deliveryChargeTaxRate: Number(cfg.deliveryChargeTaxRate || 0),
        deliveryChargeSacCode: cfg.deliveryChargeSacCode,
        invoicePrefix: cfg.invoicePrefix,
        financialYearCode: cfg.financialYearCode,
        defaultDocumentTerms: cfg.defaultDocumentTerms,
      });
      setCfg(updated);
      setFeedback('GST & billing settings saved.');
    } catch (err) {
      setError(err?.message || 'Failed to update GST settings (requires valid 15-char GSTIN when enabled).');
    } finally {
      setSaving(false);
    }
  };

  const handleSaveProductRate = async (e) => {
    e.preventDefault();
    setError('');
    setFeedback('');
    try {
      await invoiceService.configureProductTaxRate({
        productId: Number(taxRateForm.productId),
        hsnCode: taxRateForm.hsnCode.trim(),
        taxClassification: taxRateForm.taxClassification,
        gstRate: Number(taxRateForm.gstRate || 0),
      });
      setFeedback('Product tax rate & HSN saved cleanly.');
      handleProductChange(taxRateForm.productId);
    } catch (err) {
      setError(err?.message || 'Unable to configure product tax rate.');
    }
  };

  return (
    <DashboardLayout
      title="GST & Tax Configuration"
      roleLabel={isSuperAdmin ? 'Super Admin' : 'Administrator'}
      breadcrumbs={[{ label: 'Admin', to: ROUTES.ADMIN_DASHBOARD }, { label: 'GST Settings' }]}
      navItems={isSuperAdmin ? SUPER_ADMIN_NAV : ADMIN_NAV}
    >
      {loading ? (
        <LoadingSpinner label="Loading Indian GST setup..." />
      ) : (
        <div className="space-y-6">
          {feedback && <div className="rounded-xl border border-emerald-200 bg-mint-bg p-3 text-sm text-primary">{feedback}</div>}
          {error && <ErrorMessage message={error} onRetry={loadSettings} />}

          {cfg && (
            <form onSubmit={handleSaveConfig} className="rounded-2xl border border-gray-200 bg-white p-6 shadow-xs space-y-4">
              <div className="flex flex-wrap items-center justify-between gap-2 border-b border-gray-100 pb-3">
                <div className="flex items-center gap-2">
                  <ShieldCheck className="h-5 w-5 text-primary" />
                  <h2 className="font-display text-lg font-bold text-dark">Business GST Registration</h2>
                </div>
                <label className="inline-flex items-center gap-2 text-sm font-semibold text-dark">
                  <input
                    type="checkbox"
                    disabled={!isSuperAdmin}
                    checked={Boolean(cfg.gstRegistered)}
                    onChange={(e) => setCfg({ ...cfg, gstRegistered: e.target.checked })}
                    className="h-4 w-4 rounded text-primary"
                  />
                  GST Registered Business
                </label>
              </div>

              <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-3 text-sm">
                <div>
                  <label className="block text-xs font-semibold text-muted">Legal Business Name</label>
                  <input
                    type="text"
                    disabled={!isSuperAdmin}
                    value={cfg.legalBusinessName || ''}
                    onChange={(e) => setCfg({ ...cfg, legalBusinessName: e.target.value })}
                    className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2"
                  />
                </div>
                <div>
                  <label className="block text-xs font-semibold text-muted">GSTIN (Required if Registered)</label>
                  <input
                    type="text"
                    disabled={!isSuperAdmin}
                    maxLength={15}
                    placeholder="15-character GSTIN"
                    value={cfg.gstin || ''}
                    onChange={(e) => setCfg({ ...cfg, gstin: e.target.value.toUpperCase() })}
                    className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 font-mono"
                  />
                </div>
                <div>
                  <label className="block text-xs font-semibold text-muted">Home State &amp; Code</label>
                  <div className="mt-1 flex gap-2">
                    <input
                      type="text"
                      disabled={!isSuperAdmin}
                      value={cfg.stateName || ''}
                      onChange={(e) => setCfg({ ...cfg, stateName: e.target.value })}
                      className="flex-1 rounded-xl border border-gray-200 px-3 py-2"
                    />
                    <input
                      type="text"
                      disabled={!isSuperAdmin}
                      value={cfg.stateCode || ''}
                      onChange={(e) => setCfg({ ...cfg, stateCode: e.target.value })}
                      className="w-20 rounded-xl border border-gray-200 px-3 py-2"
                    />
                  </div>
                </div>
                <div>
                  <label className="block text-xs font-semibold text-muted">Invoice Prefix / FY Code</label>
                  <div className="mt-1 flex gap-2">
                    <input
                      type="text"
                      disabled={!isSuperAdmin}
                      value={cfg.invoicePrefix || 'AWM'}
                      onChange={(e) => setCfg({ ...cfg, invoicePrefix: e.target.value })}
                      className="flex-1 rounded-xl border border-gray-200 px-3 py-2"
                    />
                    <input
                      type="text"
                      disabled={!isSuperAdmin}
                      value={cfg.financialYearCode || '26-27'}
                      onChange={(e) => setCfg({ ...cfg, financialYearCode: e.target.value })}
                      className="w-24 rounded-xl border border-gray-200 px-3 py-2"
                    />
                  </div>
                </div>
                <div>
                  <label className="block text-xs font-semibold text-muted">Delivery Tax Rate (%) / SAC</label>
                  <div className="mt-1 flex gap-2">
                    <input
                      type="number"
                      step="0.01"
                      disabled={!isSuperAdmin}
                      value={cfg.deliveryChargeTaxRate ?? 0}
                      onChange={(e) => setCfg({ ...cfg, deliveryChargeTaxRate: e.target.value })}
                      className="w-24 rounded-xl border border-gray-200 px-3 py-2"
                    />
                    <input
                      type="text"
                      disabled={!isSuperAdmin}
                      value={cfg.deliveryChargeSacCode || ''}
                      onChange={(e) => setCfg({ ...cfg, deliveryChargeSacCode: e.target.value })}
                      className="flex-1 rounded-xl border border-gray-200 px-3 py-2"
                    />
                  </div>
                </div>
                <div className="flex items-end">
                  <label className="inline-flex items-center gap-2 text-xs font-semibold text-dark">
                    <input
                      type="checkbox"
                      disabled={!isSuperAdmin}
                      checked={Boolean(cfg.pricesTaxInclusive)}
                      onChange={(e) => setCfg({ ...cfg, pricesTaxInclusive: e.target.checked })}
                      className="h-4 w-4 rounded text-primary"
                    />
                    Catalog Prices Tax-Inclusive
                  </label>
                </div>
              </div>

              {isSuperAdmin && (
                <div className="flex justify-end pt-2">
                  <button
                    type="submit"
                    disabled={saving}
                    className="inline-flex items-center gap-2 rounded-xl bg-primary px-5 py-2.5 text-xs font-semibold text-white hover:bg-primary-dark"
                  >
                    {saving ? <Loader2 className="h-4 w-4 animate-spin" /> : <Save className="h-4 w-4" />}
                    Save GST Settings
                  </button>
                </div>
              )}
            </form>
          )}

          {/* Per-Product HSN & GST Rate Config */}
          <form onSubmit={handleSaveProductRate} className="rounded-2xl border border-gray-200 bg-white p-6 shadow-xs space-y-4">
            <h2 className="font-display text-lg font-bold text-dark">Product HSN &amp; GST Classification</h2>
            <p className="text-xs text-muted">
              Fresh unprocessed vegetables default to GST-EXEMPT (0%). Configure taxable processed/packaged wholesale produce individually here.
            </p>
            <div className="grid grid-cols-1 gap-4 sm:grid-cols-4 text-sm">
              <select
                required
                value={taxRateForm.productId}
                onChange={(e) => handleProductChange(e.target.value)}
                className="rounded-xl border border-gray-200 px-3 py-2"
              >
                <option value="">Select Product</option>
                {products.map((p) => (
                  <option key={p.id} value={p.id}>{p.name} ({p.sku})</option>
                ))}
              </select>
              <input
                type="text"
                placeholder="HSN Code (e.g. 0709)"
                value={taxRateForm.hsnCode}
                onChange={(e) => setTaxRateForm({ ...taxRateForm, hsnCode: e.target.value })}
                className="rounded-xl border border-gray-200 px-3 py-2"
              />
              <select
                value={taxRateForm.taxClassification}
                onChange={(e) => setTaxRateForm({ ...taxRateForm, taxClassification: e.target.value, gstRate: e.target.value === 'TAXABLE' ? taxRateForm.gstRate : '0.00' })}
                className="rounded-xl border border-gray-200 px-3 py-2"
              >
                <option value="EXEMPT">EXEMPT (0%)</option>
                <option value="NIL_RATED">NIL RATED (0%)</option>
                <option value="TAXABLE">TAXABLE</option>
                <option value="NON_GST">NON GST</option>
              </select>
              <input
                type="number"
                step="0.01"
                disabled={taxRateForm.taxClassification !== 'TAXABLE'}
                value={taxRateForm.gstRate}
                onChange={(e) => setTaxRateForm({ ...taxRateForm, gstRate: e.target.value })}
                placeholder="GST Rate %"
                className="rounded-xl border border-gray-200 px-3 py-2"
              />
            </div>
            <div className="flex justify-end">
              <button type="submit" className="rounded-xl bg-primary px-4 py-2 text-xs font-semibold text-white hover:bg-primary-dark">
                Apply Product Tax Rule
              </button>
            </div>
            {productRates.length > 0 && (
              <div className="rounded-xl bg-surface p-3 text-xs space-y-1">
                <p className="font-bold text-dark">Historical Tax Rates:</p>
                {productRates.map((r) => (
                  <p key={r.id} className="text-muted">
                    {r.taxClassification} · HSN {r.hsnCode || '-'} · GST {r.gstRate}% · From {r.effectiveFrom} ({r.active ? 'ACTIVE' : 'ARCHIVED'})
                  </p>
                ))}
              </div>
            )}
          </form>
        </div>
      )}
    </DashboardLayout>
  );
}
