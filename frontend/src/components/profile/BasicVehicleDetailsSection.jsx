import { useEffect, useState } from 'react';
import { CheckCircle2, Edit3, Truck, X } from 'lucide-react';
import DocumentStatusBadge from './DocumentStatusBadge';
import Button from '../common/Button';
import { kycService } from '../../services/kycService';

const VEHICLE_TYPES = [
  'TWO_WHEELER',
  'THREE_WHEELER',
  'MINI_TRUCK',
  'PICKUP_TRUCK',
  'VAN',
  'TRUCK',
  'OTHER',
];

const AVAILABILITY_STATUSES = ['AVAILABLE', 'OFFLINE', 'ON_LEAVE'];

export default function BasicVehicleDetailsSection({ vehicleProfile, onRefresh }) {
  const [editing, setEditing] = useState(false);
  const [form, setForm] = useState({
    vehicleType: 'MINI_TRUCK',
    vehicleNumber: '',
    vehicleOwnerName: '',
    vehicleManufacturer: '',
    vehicleModel: '',
    serviceArea: '',
    maxCapacityKg: '500',
    availabilityStatus: 'OFFLINE',
  });
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');
  const [savedMsg, setSavedMsg] = useState('');

  useEffect(() => {
    if (vehicleProfile) {
      setForm({
        vehicleType: vehicleProfile.vehicleType || 'MINI_TRUCK',
        vehicleNumber: vehicleProfile.vehicleNumber || '',
        vehicleOwnerName: vehicleProfile.vehicleOwnerName || '',
        vehicleManufacturer: vehicleProfile.vehicleManufacturer || '',
        vehicleModel: vehicleProfile.vehicleModel || '',
        serviceArea: vehicleProfile.serviceArea || '',
        maxCapacityKg: vehicleProfile.maxCapacityKg != null ? String(vehicleProfile.maxCapacityKg) : '500',
        availabilityStatus: vehicleProfile.availabilityStatus || 'OFFLINE',
      });
    }
  }, [vehicleProfile]);

  const handleSaveVehicle = async (e) => {
    e.preventDefault();
    setError('');
    setSavedMsg('');
    if (!form.vehicleNumber.trim()) {
      setError('Vehicle registration number is required.');
      return;
    }
    const cap = Number(form.maxCapacityKg);
    if (Number.isNaN(cap) || cap < 1) {
      setError('Maximum vehicle capacity (kg) must be at least 1 kg.');
      return;
    }
    setSaving(true);
    try {
      await kycService.saveVehicleProfile({
        vehicleType: form.vehicleType,
        vehicleNumber: form.vehicleNumber.trim().toUpperCase(),
        vehicleOwnerName: form.vehicleOwnerName.trim() || null,
        vehicleManufacturer: form.vehicleManufacturer.trim() || null,
        vehicleModel: form.vehicleModel.trim() || null,
        serviceArea: form.serviceArea.trim() || null,
        maxCapacityKg: cap,
        availabilityStatus:
          vehicleProfile?.availabilityStatus === 'ON_DELIVERY'
            ? undefined
            : form.availabilityStatus,
      });
      setSavedMsg('Basic vehicle details updated cleanly (existing verification status preserved).');
      setEditing(false);
      onRefresh?.();
    } catch (err) {
      setError(err?.message || 'Unable to update vehicle details.');
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="rounded-2xl border border-gray-100 bg-white p-6 shadow-sm space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div className="flex items-center gap-2">
          <Truck className="h-5 w-5 text-primary" aria-hidden="true" />
          <h2 className="font-display text-lg font-bold text-dark">Basic Vehicle Details</h2>
        </div>
        <div className="flex flex-wrap items-center gap-2.5 text-xs">
          <span className="text-muted">Vehicle Verification Status:</span>
          <DocumentStatusBadge status={vehicleProfile?.verificationStatus || 'PENDING'} />
          {!editing ? (
            <Button
              type="button"
              variant="outline"
              size="sm"
              onClick={() => {
                setSavedMsg('');
                setError('');
                setEditing(true);
              }}
            >
              <Edit3 className="h-4 w-4" aria-hidden="true" />
              Edit Vehicle Details
            </Button>
          ) : (
            <Button type="button" variant="outline" size="sm" onClick={() => setEditing(false)}>
              <X className="h-4 w-4" aria-hidden="true" />
              Cancel
            </Button>
          )}
        </div>
      </div>

      {error && <p role="alert" className="rounded-xl bg-red-50 px-3 py-2 text-xs font-medium text-danger">{error}</p>}
      {savedMsg && (
        <p className="flex items-center gap-1.5 rounded-xl bg-mint-bg px-3 py-2 text-xs font-medium text-primary">
          <CheckCircle2 className="h-4 w-4 text-secondary" />
          {savedMsg}
        </p>
      )}

      {!editing ? (
        <dl className="grid grid-cols-1 gap-4 text-xs sm:grid-cols-2 lg:grid-cols-3">
          <div className="rounded-xl bg-surface/60 p-3">
            <dt className="text-muted">Vehicle Type</dt>
            <dd className="mt-1 font-bold text-dark">{vehicleProfile?.vehicleType?.replaceAll('_', ' ') || '—'}</dd>
          </div>
          <div className="rounded-xl bg-surface/60 p-3">
            <dt className="text-muted">Registration Number</dt>
            <dd className="mt-1 font-mono font-bold text-dark">{vehicleProfile?.vehicleNumber || '—'}</dd>
          </div>
          <div className="rounded-xl bg-surface/60 p-3">
            <dt className="text-muted">Vehicle Owner Name</dt>
            <dd className="mt-1 font-semibold text-dark">{vehicleProfile?.vehicleOwnerName || '—'}</dd>
          </div>
          <div className="rounded-xl bg-surface/60 p-3">
            <dt className="text-muted">Manufacturer &amp; Model</dt>
            <dd className="mt-1 font-semibold text-dark">
              {[vehicleProfile?.vehicleManufacturer, vehicleProfile?.vehicleModel].filter(Boolean).join(' · ') || '—'}
            </dd>
          </div>
          <div className="rounded-xl bg-surface/60 p-3">
            <dt className="text-muted">Capacity &amp; Service Area</dt>
            <dd className="mt-1 font-semibold text-dark">
              {vehicleProfile?.maxCapacityKg != null ? `${vehicleProfile.maxCapacityKg} kg` : '500 kg'} ·{' '}
              {vehicleProfile?.serviceArea || 'All Delivery Zones'}
            </dd>
          </div>
          <div className="rounded-xl bg-surface/60 p-3">
            <dt className="text-muted">Dispatch Availability</dt>
            <dd className="mt-1 font-semibold text-primary">
              {vehicleProfile?.availabilityStatus?.replaceAll('_', ' ') || 'OFFLINE'}
            </dd>
          </div>
        </dl>
      ) : (
        <form onSubmit={handleSaveVehicle} className="space-y-4">
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-3">
            <div>
              <label htmlFor="veh-type" className="block text-xs font-semibold text-dark">Vehicle Type *</label>
              <select
                id="veh-type"
                value={form.vehicleType}
                onChange={(e) => setForm((p) => ({ ...p, vehicleType: e.target.value }))}
                className="mt-1 w-full rounded-xl border border-gray-200 bg-white px-3 py-2 text-xs focus:border-primary focus:outline-none"
              >
                {VEHICLE_TYPES.map((t) => (
                  <option key={t} value={t}>{t.replaceAll('_', ' ')}</option>
                ))}
              </select>
            </div>
            <div>
              <label htmlFor="veh-number" className="block text-xs font-semibold text-dark">Registration Number *</label>
              <input
                id="veh-number"
                type="text"
                value={form.vehicleNumber}
                onChange={(e) => setForm((p) => ({ ...p, vehicleNumber: e.target.value.toUpperCase() }))}
                placeholder="TN01AB1234"
                className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 font-mono text-xs uppercase focus:border-primary focus:outline-none"
              />
            </div>
            <div>
              <label htmlFor="veh-owner" className="block text-xs font-semibold text-dark">Vehicle Owner Name</label>
              <input
                id="veh-owner"
                type="text"
                value={form.vehicleOwnerName}
                onChange={(e) => setForm((p) => ({ ...p, vehicleOwnerName: e.target.value }))}
                className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-xs focus:border-primary focus:outline-none"
              />
            </div>
            <div>
              <label htmlFor="veh-manufacturer" className="block text-xs font-semibold text-dark">Manufacturer</label>
              <input
                id="veh-manufacturer"
                type="text"
                value={form.vehicleManufacturer}
                onChange={(e) => setForm((p) => ({ ...p, vehicleManufacturer: e.target.value }))}
                placeholder="e.g. Tata / Ashok Leyland / Mahindra"
                className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-xs focus:border-primary focus:outline-none"
              />
            </div>
            <div>
              <label htmlFor="veh-model" className="block text-xs font-semibold text-dark">Vehicle Model</label>
              <input
                id="veh-model"
                type="text"
                value={form.vehicleModel}
                onChange={(e) => setForm((p) => ({ ...p, vehicleModel: e.target.value }))}
                placeholder="e.g. Ace Gold"
                className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-xs focus:border-primary focus:outline-none"
              />
            </div>
            <div>
              <label htmlFor="veh-service-area" className="block text-xs font-semibold text-dark">Service Area</label>
              <input
                id="veh-service-area"
                type="text"
                value={form.serviceArea}
                onChange={(e) => setForm((p) => ({ ...p, serviceArea: e.target.value }))}
                placeholder="e.g. Koyambedu / Chennai South"
                className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-xs focus:border-primary focus:outline-none"
              />
            </div>
            <div>
              <label htmlFor="veh-capacity-kg" className="block text-xs font-semibold text-dark">Max Capacity (kg)</label>
              <input
                id="veh-capacity-kg"
                type="number"
                min={1}
                step="0.5"
                value={form.maxCapacityKg}
                onChange={(e) => setForm((p) => ({ ...p, maxCapacityKg: e.target.value }))}
                className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-xs focus:border-primary focus:outline-none"
              />
            </div>
            <div>
              <label htmlFor="veh-availability" className="block text-xs font-semibold text-dark">Availability Status</label>
              <select
                id="veh-availability"
                disabled={vehicleProfile?.availabilityStatus === 'ON_DELIVERY'}
                value={form.availabilityStatus}
                onChange={(e) => setForm((p) => ({ ...p, availabilityStatus: e.target.value }))}
                className="mt-1 w-full rounded-xl border border-gray-200 bg-white px-3 py-2 text-xs focus:border-primary focus:outline-none disabled:bg-gray-100"
              >
                {AVAILABILITY_STATUSES.map((st) => (
                  <option key={st} value={st}>{st.replaceAll('_', ' ')}</option>
                ))}
                {vehicleProfile?.availabilityStatus === 'ON_DELIVERY' && (
                  <option value="ON_DELIVERY">ON DELIVERY</option>
                )}
              </select>
            </div>
          </div>

          <Button type="submit" size="sm" disabled={saving}>
            {saving ? 'Saving Vehicle Info...' : 'Save Vehicle Details'}
          </Button>
        </form>
      )}
    </div>
  );
}
