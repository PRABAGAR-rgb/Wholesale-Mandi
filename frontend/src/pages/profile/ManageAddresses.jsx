import { useCallback, useEffect, useState } from 'react';
import { Check, Loader2, MapPin, Plus, Trash2 } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { getNavConfigForRoles } from '../../components/dashboard/dashboardNavConfig';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import EmptyState from '../../components/common/EmptyState';
import { addressService } from '../../services/addressService';
import { useAuth } from '../../hooks/useAuth';
import { ADDRESS_TYPE_OPTIONS } from '../../constants/roles';
import { isValidIndianPin, isValidPhone } from '../../utils/validation';

const INITIAL_FORM = {
  addressType: 'BUSINESS',
  recipientName: '',
  phoneNumber: '',
  addressLine1: '',
  addressLine2: '',
  landmark: '',
  city: '',
  district: '',
  state: '',
  postalCode: '',
  country: 'India',
  isDefault: false,
};

export default function ManageAddresses() {
  const { roles } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles);

  const [addresses, setAddresses] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [showForm, setShowForm] = useState(false);
  const [form, setForm] = useState(INITIAL_FORM);
  const [formError, setFormError] = useState('');
  const [saving, setSaving] = useState(false);

  const loadAddresses = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const res = await addressService.listAddresses();
      setAddresses(res.data || []);
    } catch (err) {
      setError(err?.message || 'Unable to load saved addresses.');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadAddresses();
  }, [loadAddresses]);

  const handleCreate = async (e) => {
    e.preventDefault();
    setFormError('');
    if (!form.recipientName.trim() || !form.addressLine1.trim() || !form.city.trim() || !form.state.trim()) {
      setFormError('Recipient, address line 1, city, and state are required.');
      return;
    }
    if (!isValidPhone(form.phoneNumber)) {
      setFormError('Enter a valid phone number.');
      return;
    }
    if (form.country.trim().toLowerCase() === 'india' && !isValidIndianPin(form.postalCode)) {
      setFormError('Enter a valid 6-digit Indian PIN code.');
      return;
    }

    setSaving(true);
    try {
      await addressService.createAddress(form);
      setForm(INITIAL_FORM);
      setShowForm(false);
      await loadAddresses();
    } catch (err) {
      setFormError(err?.message || 'Unable to save address.');
    } finally {
      setSaving(false);
    }
  };

  const handleSetDefault = async (id) => {
    try {
      await addressService.setDefaultAddress(id);
      await loadAddresses();
    } catch (err) {
      setError(err?.message || 'Unable to set default address.');
    }
  };

  const handleDelete = async (id) => {
    try {
      await addressService.deleteAddress(id);
      await loadAddresses();
    } catch (err) {
      setError(err?.message || 'Unable to delete address.');
    }
  };

  return (
    <DashboardLayout
      title="Saved Addresses"
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'Profile', to: '/profile' }, { label: 'Addresses' }]}
      navItems={navItems}
    >
      <div className="space-y-5">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <p className="text-sm text-muted">
            Manage business, warehouse, and home delivery locations.
          </p>
          <button
            type="button"
            onClick={() => setShowForm((v) => !v)}
            className="inline-flex items-center gap-2 rounded-xl bg-primary px-4 py-2 text-sm font-semibold text-white hover:bg-primary-dark cursor-pointer"
          >
            <Plus className="h-4 w-4" aria-hidden="true" />
            Add Address
          </button>
        </div>

        {showForm && (
          <form onSubmit={handleCreate} className="space-y-4 rounded-2xl border border-emerald-100 bg-white p-6 shadow-sm">
            <h2 className="font-display text-base font-bold text-dark">New Address</h2>
            {formError && <p className="text-xs font-medium text-danger">{formError}</p>}
            <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
              <div>
                <label htmlFor="addr-type" className="block text-xs font-semibold text-dark">
                  Address Type
                </label>
                <select
                  id="addr-type"
                  value={form.addressType}
                  onChange={(e) => setForm((p) => ({ ...p, addressType: e.target.value }))}
                  className="mt-1 w-full rounded-xl border border-gray-200 bg-white px-3 py-2 text-sm"
                >
                  {ADDRESS_TYPE_OPTIONS.map((o) => (
                    <option key={o.value} value={o.value}>
                      {o.label}
                    </option>
                  ))}
                </select>
              </div>
              <div>
                <label htmlFor="addr-recip" className="block text-xs font-semibold text-dark">
                  Recipient Name
                </label>
                <input
                  id="addr-recip"
                  type="text"
                  value={form.recipientName}
                  onChange={(e) => setForm((p) => ({ ...p, recipientName: e.target.value }))}
                  className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
                />
              </div>
              <div>
                <label htmlFor="addr-phone" className="block text-xs font-semibold text-dark">
                  Phone Number
                </label>
                <input
                  id="addr-phone"
                  type="tel"
                  value={form.phoneNumber}
                  onChange={(e) => setForm((p) => ({ ...p, phoneNumber: e.target.value }))}
                  placeholder="+919876543210"
                  className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
                />
              </div>
              <div>
                <label htmlFor="addr-pin" className="block text-xs font-semibold text-dark">
                  Postal / PIN Code
                </label>
                <input
                  id="addr-pin"
                  type="text"
                  value={form.postalCode}
                  onChange={(e) => setForm((p) => ({ ...p, postalCode: e.target.value }))}
                  placeholder="560001"
                  className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
                />
              </div>
              <div className="sm:col-span-2">
                <label htmlFor="addr-line1" className="block text-xs font-semibold text-dark">
                  Address Line 1
                </label>
                <input
                  id="addr-line1"
                  type="text"
                  value={form.addressLine1}
                  onChange={(e) => setForm((p) => ({ ...p, addressLine1: e.target.value }))}
                  className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
                />
              </div>
              <div>
                <label htmlFor="addr-city" className="block text-xs font-semibold text-dark">
                  City
                </label>
                <input
                  id="addr-city"
                  type="text"
                  value={form.city}
                  onChange={(e) => setForm((p) => ({ ...p, city: e.target.value }))}
                  className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
                />
              </div>
              <div>
                <label htmlFor="addr-state" className="block text-xs font-semibold text-dark">
                  State
                </label>
                <input
                  id="addr-state"
                  type="text"
                  value={form.state}
                  onChange={(e) => setForm((p) => ({ ...p, state: e.target.value }))}
                  className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
                />
              </div>
            </div>

            <label className="flex items-center gap-2 text-xs text-dark">
              <input
                type="checkbox"
                checked={form.isDefault}
                onChange={(e) => setForm((p) => ({ ...p, isDefault: e.target.checked }))}
                className="h-4 w-4 rounded border-gray-300 text-primary"
              />
              Set as default address
            </label>

            <div className="flex justify-end gap-2">
              <button
                type="button"
                onClick={() => setShowForm(false)}
                className="rounded-xl border border-gray-200 px-4 py-2 text-xs font-semibold text-dark cursor-pointer"
              >
                Cancel
              </button>
              <button
                type="submit"
                disabled={saving}
                className="inline-flex items-center gap-2 rounded-xl bg-primary px-4 py-2 text-xs font-semibold text-white hover:bg-primary-dark disabled:opacity-60 cursor-pointer"
              >
                {saving && <Loader2 className="h-3.5 w-3.5 animate-spin" />}
                Save Address
              </button>
            </div>
          </form>
        )}

        {error && <ErrorMessage message={error} onRetry={loadAddresses} />}

        {loading ? (
          <LoadingSpinner label="Loading saved addresses..." />
        ) : addresses.length === 0 ? (
          <EmptyState
            icon={MapPin}
            title="No saved addresses yet"
            description="Add a business, warehouse, or home delivery address to get started."
          />
        ) : (
          <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
            {addresses.map((addr) => (
              <div
                key={addr.id}
                className="flex flex-col justify-between rounded-2xl border border-gray-100 bg-white p-5 shadow-sm"
              >
                <div>
                  <div className="flex items-center justify-between gap-2">
                    <span className="rounded-full bg-mint-bg px-2.5 py-0.5 text-xs font-semibold text-primary">
                      {addr.addressType}
                    </span>
                    {addr.isDefault && (
                      <span className="rounded-full bg-emerald-100 px-2.5 py-0.5 text-[11px] font-bold text-primary">
                        Default
                      </span>
                    )}
                  </div>
                  <h3 className="mt-3 font-display text-base font-bold text-dark">
                    {addr.recipientName}
                  </h3>
                  <p className="mt-1 text-xs text-muted">{addr.phoneNumber}</p>
                  <p className="mt-2 text-sm text-dark">
                    {addr.addressLine1}
                    {addr.addressLine2 ? `, ${addr.addressLine2}` : ''}
                  </p>
                  <p className="text-xs text-muted">
                    {addr.city}, {addr.state} - {addr.postalCode}, {addr.country}
                  </p>
                </div>

                <div className="mt-4 flex flex-wrap gap-2 border-t border-gray-100 pt-3">
                  {!addr.isDefault && (
                    <button
                      type="button"
                      onClick={() => handleSetDefault(addr.id)}
                      className="inline-flex items-center gap-1 rounded-lg bg-mint-bg px-3 py-1.5 text-xs font-semibold text-primary hover:bg-emerald-100 cursor-pointer"
                    >
                      <Check className="h-3.5 w-3.5" />
                      Set Default
                    </button>
                  )}
                  <button
                    type="button"
                    onClick={() => handleDelete(addr.id)}
                    className="inline-flex items-center gap-1 rounded-lg bg-red-50 px-3 py-1.5 text-xs font-semibold text-danger hover:bg-red-100 cursor-pointer"
                  >
                    <Trash2 className="h-3.5 w-3.5" />
                    Delete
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
