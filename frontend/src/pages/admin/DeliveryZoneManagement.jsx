import { useCallback, useEffect, useState } from 'react';
import { Loader2, MapPin, Plus, Power } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { getNavConfigForRoles } from '../../components/dashboard/dashboardNavConfig';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import { deliveryService } from '../../services/deliveryService';
import { useAuth } from '../../hooks/useAuth';
import { ROUTES } from '../../constants/routes';
import { formatCurrency } from '../../utils/currencyFormatter';

const EMPTY_ZONE = {
  zoneName: '',
  zoneCode: '',
  city: '',
  district: '',
  state: '',
  pincodesText: '',
  baseDeliveryCharge: '150',
  freeDeliveryThreshold: '5000',
  minimumOrderAmount: '500',
  estimatedDeliveryHours: '24',
  sameDaySupported: false,
  cutoffHourIst: '14',
  active: true,
};

export default function DeliveryZoneManagement() {
  const { roles, permissions } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles, permissions);

  const [zones, setZones] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [editingId, setEditingId] = useState(null);
  const [form, setForm] = useState(EMPTY_ZONE);
  const [saving, setSaving] = useState(false);
  const [feedback, setFeedback] = useState('');

  const loadZones = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const list = await deliveryService.listAllZonesAdmin();
      setZones(list);
    } catch (err) {
      setError(err?.message || 'Unable to load delivery zones.');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadZones();
  }, [loadZones]);

  const handleSubmit = async (e) => {
    e.preventDefault();
    setSaving(true);
    setFeedback('');
    try {
      const payload = {
        zoneName: form.zoneName,
        zoneCode: form.zoneCode,
        city: form.city,
        district: form.district || null,
        state: form.state,
        pincodes: form.pincodesText
          .split(/[\s,;]+/)
          .map((p) => p.trim())
          .filter(Boolean),
        baseDeliveryCharge: Number(form.baseDeliveryCharge || 0),
        freeDeliveryThreshold: form.freeDeliveryThreshold ? Number(form.freeDeliveryThreshold) : null,
        minimumOrderAmount: Number(form.minimumOrderAmount || 0),
        estimatedDeliveryHours: Number(form.estimatedDeliveryHours || 24),
        sameDaySupported: Boolean(form.sameDaySupported),
        cutoffHourIst: Number(form.cutoffHourIst || 14),
        active: Boolean(form.active),
      };
      if (editingId) {
        await deliveryService.updateZoneAdmin(editingId, payload);
        setFeedback('Delivery zone updated.');
      } else {
        await deliveryService.createZoneAdmin(payload);
        setFeedback('Delivery zone created.');
      }
      setEditingId(null);
      setForm(EMPTY_ZONE);
      await loadZones();
    } catch (err) {
      setFeedback(err?.message || 'Failed to save delivery zone.');
    } finally {
      setSaving(false);
    }
  };

  const handleEdit = (zone) => {
    setEditingId(zone.id);
    setForm({
      zoneName: zone.zoneName,
      zoneCode: zone.zoneCode,
      city: zone.city,
      district: zone.district || '',
      state: zone.state,
      pincodesText: (zone.pincodes || []).join(', '),
      baseDeliveryCharge: String(zone.baseDeliveryCharge ?? 0),
      freeDeliveryThreshold: zone.freeDeliveryThreshold != null ? String(zone.freeDeliveryThreshold) : '',
      minimumOrderAmount: String(zone.minimumOrderAmount ?? 0),
      estimatedDeliveryHours: String(zone.estimatedDeliveryHours ?? 24),
      sameDaySupported: Boolean(zone.sameDaySupported),
      cutoffHourIst: String(zone.cutoffHourIst ?? 14),
      active: Boolean(zone.active),
    });
  };

  const handleToggle = async (zone) => {
    try {
      await deliveryService.toggleZoneStatusAdmin(zone.id, !zone.active);
      await loadZones();
    } catch (err) {
      setFeedback(err?.message || 'Failed to toggle zone status.');
    }
  };

  return (
    <DashboardLayout
      title="Delivery Zone Management"
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'Admin', to: ROUTES.ADMIN_DASHBOARD }, { label: 'Delivery Zones' }]}
      navItems={navItems}
    >
      <div className="space-y-6">
        <form onSubmit={handleSubmit} className="rounded-2xl border border-gray-200 bg-white p-6 shadow-xs space-y-4">
          <h2 className="font-display text-base font-bold text-dark">
            {editingId ? 'Edit Serviceable Delivery Zone' : 'Add Serviceable Delivery Zone'}
          </h2>
          {feedback && (
            <div className="rounded-xl bg-emerald-50 px-4 py-2.5 text-sm font-medium text-emerald-900">
              {feedback}
            </div>
          )}

          <div className="grid grid-cols-1 gap-3 sm:grid-cols-3">
            <input
              type="text"
              required
              placeholder="Zone Name *"
              value={form.zoneName}
              onChange={(e) => setForm({ ...form, zoneName: e.target.value })}
              className="rounded-xl border border-gray-200 px-3 py-2 text-sm"
            />
            <input
              type="text"
              required
              placeholder="Zone Code (e.g. MADURAI-HUB) *"
              value={form.zoneCode}
              onChange={(e) => setForm({ ...form, zoneCode: e.target.value })}
              className="rounded-xl border border-gray-200 px-3 py-2 text-sm"
            />
            <input
              type="text"
              required
              placeholder="City *"
              value={form.city}
              onChange={(e) => setForm({ ...form, city: e.target.value })}
              className="rounded-xl border border-gray-200 px-3 py-2 text-sm"
            />
            <input
              type="text"
              required
              placeholder="State *"
              value={form.state}
              onChange={(e) => setForm({ ...form, state: e.target.value })}
              className="rounded-xl border border-gray-200 px-3 py-2 text-sm"
            />
            <input
              type="number"
              min="0"
              step="0.01"
              required
              placeholder="Delivery Charge (Rs.)"
              value={form.baseDeliveryCharge}
              onChange={(e) => setForm({ ...form, baseDeliveryCharge: e.target.value })}
              className="rounded-xl border border-gray-200 px-3 py-2 text-sm"
            />
            <input
              type="number"
              min="0"
              step="0.01"
              placeholder="Free Delivery Above (Rs.)"
              value={form.freeDeliveryThreshold}
              onChange={(e) => setForm({ ...form, freeDeliveryThreshold: e.target.value })}
              className="rounded-xl border border-gray-200 px-3 py-2 text-sm"
            />
            <input
              type="number"
              min="0"
              step="0.01"
              required
              placeholder="Min. Order Amount (Rs.)"
              value={form.minimumOrderAmount}
              onChange={(e) => setForm({ ...form, minimumOrderAmount: e.target.value })}
              className="rounded-xl border border-gray-200 px-3 py-2 text-sm"
            />
            <input
              type="number"
              min="1"
              required
              placeholder="Est. Hours"
              value={form.estimatedDeliveryHours}
              onChange={(e) => setForm({ ...form, estimatedDeliveryHours: e.target.value })}
              className="rounded-xl border border-gray-200 px-3 py-2 text-sm"
            />
            <label className="inline-flex items-center gap-2 rounded-xl border border-gray-200 px-3 py-2 text-sm">
              <input
                type="checkbox"
                checked={form.sameDaySupported}
                onChange={(e) => setForm({ ...form, sameDaySupported: e.target.checked })}
              />
              Same-Day Dispatch
            </label>
          </div>

          <textarea
            rows={2}
            required
            placeholder="Comma-separated 6-digit Indian PIN codes (e.g. 600092, 600001, 600028) *"
            value={form.pincodesText}
            onChange={(e) => setForm({ ...form, pincodesText: e.target.value })}
            className="w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
          />

          <div className="flex justify-end gap-2">
            {editingId && (
              <button
                type="button"
                onClick={() => {
                  setEditingId(null);
                  setForm(EMPTY_ZONE);
                }}
                className="rounded-xl border border-gray-200 px-4 py-2 text-xs font-semibold text-dark"
              >
                Cancel Edit
              </button>
            )}
            <button
              type="submit"
              disabled={saving}
              className="inline-flex items-center gap-1.5 rounded-xl bg-primary px-5 py-2 text-xs font-semibold text-white hover:bg-primary-dark"
            >
              {saving ? <Loader2 className="h-3.5 w-3.5 animate-spin" /> : <Plus className="h-3.5 w-3.5" />}
              {editingId ? 'Update Zone' : 'Save Zone'}
            </button>
          </div>
        </form>

        {loading ? (
          <LoadingSpinner label="Loading delivery zones..." />
        ) : error ? (
          <ErrorMessage message={error} onRetry={loadZones} />
        ) : (
          <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
            {zones.map((zone) => (
              <div key={zone.id} className="rounded-2xl border border-gray-200 bg-white p-5 shadow-xs">
                <div className="flex items-start justify-between gap-2">
                  <div>
                    <p className="inline-flex items-center gap-1.5 font-display text-base font-bold text-dark">
                      <MapPin className="h-4 w-4 text-primary" />
                      {zone.zoneName}
                    </p>
                    <p className="text-xs text-muted">
                      {zone.zoneCode} · {zone.city}, {zone.state}
                    </p>
                  </div>
                  <span
                    className={`rounded-full px-2.5 py-0.5 text-xs font-semibold ${
                      zone.active ? 'bg-emerald-50 text-emerald-800' : 'bg-gray-100 text-gray-600'
                    }`}
                  >
                    {zone.active ? 'ACTIVE' : 'INACTIVE'}
                  </span>
                </div>

                <div className="mt-3 text-xs text-muted space-y-1">
                  <p>
                    Fee: <strong className="text-dark">{formatCurrency(zone.baseDeliveryCharge)}</strong> · Free over{' '}
                    <strong className="text-dark">{zone.freeDeliveryThreshold ? formatCurrency(zone.freeDeliveryThreshold) : 'N/A'}</strong> · Min Order{' '}
                    <strong className="text-dark">{formatCurrency(zone.minimumOrderAmount)}</strong>
                  </p>
                  <p className="break-all">PINs: {(zone.pincodes || []).join(', ')}</p>
                </div>

                <div className="mt-4 flex justify-end gap-2">
                  <button
                    type="button"
                    onClick={() => handleEdit(zone)}
                    className="rounded-lg border border-gray-200 px-3 py-1.5 text-xs font-semibold text-dark hover:border-primary"
                  >
                    Edit
                  </button>
                  <button
                    type="button"
                    onClick={() => handleToggle(zone)}
                    className="inline-flex items-center gap-1 rounded-lg border border-emerald-200 bg-mint-bg px-3 py-1.5 text-xs font-semibold text-primary"
                  >
                    <Power className="h-3.5 w-3.5" />
                    {zone.active ? 'Disable' : 'Enable'}
                  </button>
                </div>
              </div>
            ))}
          </div>
        )}
      </div>
    </DashboardLayout>
  );
}
