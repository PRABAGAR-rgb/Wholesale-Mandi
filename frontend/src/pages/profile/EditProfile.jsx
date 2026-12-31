import { useEffect, useState } from 'react';
import { Navigate } from 'react-router-dom';
import { CheckCircle2, Loader2 } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { getNavConfigForRoles } from '../../components/dashboard/dashboardNavConfig';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import { profileService } from '../../services/profileService';
import { useAuth } from '../../hooks/useAuth';
import { BUSINESS_TYPE_OPTIONS, ROLES } from '../../constants/roles';
import { ROUTES } from '../../constants/routes';

export default function EditProfile() {
  const { roles, updateProfile } = useAuth();
  const isDeliveryOnly =
    roles.includes(ROLES.DELIVERY_PARTNER) &&
    !roles.some((r) => [ROLES.CUSTOMER, ROLES.SUPPLIER, ROLES.ADMIN, ROLES.SUPER_ADMIN].includes(r));
  const { roleLabel, navItems } = getNavConfigForRoles(roles);

  const [personalForm, setPersonalForm] = useState({ fullName: '', phoneNumber: '' });
  const [businessCategory, setBusinessCategory] = useState(null);
  const [businessForm, setBusinessForm] = useState({});
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');
  const [successMsg, setSuccessMsg] = useState('');

  useEffect(() => {
    if (isDeliveryOnly) return;
    (async () => {
      setLoading(true);
      try {
        const pRes = await profileService.getProfile();
        setPersonalForm({
          fullName: pRes.data.fullName || '',
          phoneNumber: pRes.data.phoneNumber || '',
        });
        try {
          const bRes = await profileService.getBusinessProfile();
          setBusinessCategory(bRes.data.profileCategory);
          setBusinessForm(bRes.data);
        } catch {
          setBusinessCategory(null);
        }
      } catch (err) {
        setError(err?.message || 'Unable to load profile for editing.');
      } finally {
        setLoading(false);
      }
    })();
  }, [isDeliveryOnly]);

  if (isDeliveryOnly) {
    return <Navigate to={ROUTES.PROFILE} replace />;
  }

  const handleSave = async (e) => {
    e.preventDefault();
    setSaving(true);
    setError('');
    setSuccessMsg('');
    try {
      const updated = await profileService.updateProfile(personalForm);
      updateProfile({ fullName: updated.data.fullName });

      if (businessCategory === 'CUSTOMER') {
        await profileService.updateBusinessProfile({
          businessName: businessForm.businessName,
          businessType: businessForm.businessType,
          contactPerson: businessForm.contactPerson,
          businessPhone: businessForm.businessPhone,
        });
      } else if (businessCategory === 'SUPPLIER') {
        await profileService.updateBusinessProfile({
          supplierName: businessForm.supplierName,
          farmName: businessForm.farmName,
          description: businessForm.description,
        });
      }

      setSuccessMsg('Profile updated successfully.');
    } catch (err) {
      setError(err?.message || 'Unable to save profile changes.');
    } finally {
      setSaving(false);
    }
  };

  return (
    <DashboardLayout
      title="Edit Profile"
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'Profile', to: '/profile' }, { label: 'Edit' }]}
      navItems={navItems}
    >
      {loading ? (
        <LoadingSpinner label="Loading profile editor..." />
      ) : (
        <form onSubmit={handleSave} className="max-w-2xl space-y-6 rounded-2xl border border-gray-100 bg-white p-6 shadow-sm">
          {error && <ErrorMessage message={error} />}
          {successMsg && (
            <div className="flex items-center gap-2 rounded-xl border border-emerald-200 bg-mint-bg p-3.5 text-sm text-primary">
              <CheckCircle2 className="h-4 w-4 text-secondary" />
              <span>{successMsg}</span>
            </div>
          )}

          <div className="space-y-4">
            <h2 className="font-display text-base font-bold text-dark">Personal Details</h2>
            <div>
              <label htmlFor="edit-fullname" className="block text-xs font-semibold text-dark">
                Full Name
              </label>
              <input
                id="edit-fullname"
                type="text"
                value={personalForm.fullName}
                onChange={(e) => setPersonalForm((p) => ({ ...p, fullName: e.target.value }))}
                className="mt-1.5 w-full rounded-xl border border-gray-200 px-3.5 py-2 text-sm focus:border-primary focus:outline-none"
              />
            </div>
            <div>
              <label htmlFor="edit-phone" className="block text-xs font-semibold text-dark">
                Phone Number (changing clears prior phone verification)
              </label>
              <input
                id="edit-phone"
                type="tel"
                value={personalForm.phoneNumber}
                onChange={(e) => setPersonalForm((p) => ({ ...p, phoneNumber: e.target.value }))}
                className="mt-1.5 w-full rounded-xl border border-gray-200 px-3.5 py-2 text-sm focus:border-primary focus:outline-none"
              />
            </div>
          </div>

          {businessCategory === 'CUSTOMER' && (
            <div className="space-y-4 border-t border-gray-100 pt-5">
              <h2 className="font-display text-base font-bold text-dark">Business Details</h2>
              <div>
                <label htmlFor="edit-bizname" className="block text-xs font-semibold text-dark">
                  Business Name
                </label>
                <input
                  id="edit-bizname"
                  type="text"
                  value={businessForm.businessName || ''}
                  onChange={(e) => setBusinessForm((p) => ({ ...p, businessName: e.target.value }))}
                  className="mt-1.5 w-full rounded-xl border border-gray-200 px-3.5 py-2 text-sm focus:border-primary focus:outline-none"
                />
              </div>
              <div>
                <label htmlFor="edit-biztype" className="block text-xs font-semibold text-dark">
                  Business Type
                </label>
                <select
                  id="edit-biztype"
                  value={businessForm.businessType || 'RETAILER'}
                  onChange={(e) => setBusinessForm((p) => ({ ...p, businessType: e.target.value }))}
                  className="mt-1.5 w-full rounded-xl border border-gray-200 bg-white px-3.5 py-2 text-sm focus:border-primary focus:outline-none"
                >
                  {BUSINESS_TYPE_OPTIONS.map((o) => (
                    <option key={o.value} value={o.value}>
                      {o.label}
                    </option>
                  ))}
                </select>
              </div>
            </div>
          )}

          {businessCategory === 'SUPPLIER' && (
            <div className="space-y-4 border-t border-gray-100 pt-5">
              <h2 className="font-display text-base font-bold text-dark">Supplier Details</h2>
              <div>
                <label htmlFor="edit-supname" className="block text-xs font-semibold text-dark">
                  Supplier Name
                </label>
                <input
                  id="edit-supname"
                  type="text"
                  value={businessForm.supplierName || ''}
                  onChange={(e) => setBusinessForm((p) => ({ ...p, supplierName: e.target.value }))}
                  className="mt-1.5 w-full rounded-xl border border-gray-200 px-3.5 py-2 text-sm focus:border-primary focus:outline-none"
                />
              </div>
              <div>
                <label htmlFor="edit-supdesc" className="block text-xs font-semibold text-dark">
                  Description
                </label>
                <textarea
                  id="edit-supdesc"
                  rows={3}
                  value={businessForm.description || ''}
                  onChange={(e) => setBusinessForm((p) => ({ ...p, description: e.target.value }))}
                  className="mt-1.5 w-full rounded-xl border border-gray-200 px-3.5 py-2 text-sm focus:border-primary focus:outline-none"
                />
              </div>
            </div>
          )}

          <button
            type="submit"
            disabled={saving}
            className="inline-flex items-center gap-2 rounded-xl bg-primary px-5 py-2.5 text-sm font-semibold text-white hover:bg-primary-dark disabled:opacity-60 cursor-pointer"
          >
            {saving && <Loader2 className="h-4 w-4 animate-spin" />}
            {saving ? 'Saving...' : 'Save Changes'}
          </button>
        </form>
      )}
    </DashboardLayout>
  );
}
