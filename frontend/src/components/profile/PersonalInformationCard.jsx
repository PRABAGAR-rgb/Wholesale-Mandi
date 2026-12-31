import { useState } from 'react';
import { CheckCircle2, Edit3, MapPin, Shield, X } from 'lucide-react';
import Button from '../common/Button';
import { ROUTES } from '../../constants/routes';
import { profileService } from '../../services/profileService';
import { useAuth } from '../../hooks/useAuth';

export default function PersonalInformationCard({ personal, inlineEditable = false, onPersonalUpdated }) {
  const { updateProfile } = useAuth();
  const [editing, setEditing] = useState(false);
  const [form, setForm] = useState({ fullName: personal?.fullName || '', phoneNumber: personal?.phoneNumber || '' });
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');
  const [savedMsg, setSavedMsg] = useState('');

  const startEditing = () => {
    setForm({
      fullName: personal?.fullName || '',
      phoneNumber: personal?.phoneNumber || '',
    });
    setError('');
    setSavedMsg('');
    setEditing(true);
  };

  const handleSaveInline = async (e) => {
    e.preventDefault();
    setError('');
    setSavedMsg('');
    if (!form.fullName.trim() || !form.phoneNumber.trim()) {
      setError('Full name and phone number are required.');
      return;
    }
    setSaving(true);
    try {
      const updated = await profileService.updateProfile({
        fullName: form.fullName.trim(),
        phoneNumber: form.phoneNumber.trim(),
      });
      updateProfile({ fullName: updated?.data?.fullName || form.fullName.trim() });
      onPersonalUpdated?.(updated?.data);
      setEditing(false);
      setSavedMsg('Personal information updated cleanly.');
    } catch (err) {
      setError(err?.message || 'Unable to update personal information.');
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="rounded-2xl border border-gray-100 bg-white p-6 shadow-sm">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <h2 className="font-display text-lg font-bold text-dark">Personal Information</h2>
        <div className="flex flex-wrap gap-2">
          {inlineEditable ? (
            !editing ? (
              <Button type="button" variant="outline" size="sm" onClick={startEditing}>
                <Edit3 className="h-4 w-4" aria-hidden="true" />
                Edit Profile
              </Button>
            ) : (
              <Button type="button" variant="outline" size="sm" onClick={() => setEditing(false)}>
                <X className="h-4 w-4" aria-hidden="true" />
                Cancel
              </Button>
            )
          ) : (
            <Button to={ROUTES.PROFILE_EDIT} variant="outline" size="sm">
              <Edit3 className="h-4 w-4" aria-hidden="true" />
              Edit Profile
            </Button>
          )}
          <Button to={ROUTES.PROFILE_ADDRESSES} variant="ghost" size="sm">
            <MapPin className="h-4 w-4" aria-hidden="true" />
            Addresses
          </Button>
          <Button to={ROUTES.PROFILE_SECURITY} variant="ghost" size="sm">
            <Shield className="h-4 w-4" aria-hidden="true" />
            Security
          </Button>
        </div>
      </div>

      {savedMsg && (
        <p className="mt-3 flex items-center gap-1.5 rounded-xl bg-mint-bg px-3 py-2 text-xs font-medium text-primary">
          <CheckCircle2 className="h-4 w-4 text-secondary" />
          <span>{savedMsg}</span>
        </p>
      )}
      {error && (
        <p role="alert" className="mt-3 rounded-xl bg-red-50 px-3 py-2 text-xs font-medium text-danger">
          {error}
        </p>
      )}

      {editing ? (
        <form onSubmit={handleSaveInline} className="mt-4 grid grid-cols-1 gap-4 sm:grid-cols-2">
          <div>
            <label htmlFor="inline-fullname" className="block text-xs font-semibold text-dark">Full Name *</label>
            <input
              id="inline-fullname"
              type="text"
              value={form.fullName}
              onChange={(e) => setForm((p) => ({ ...p, fullName: e.target.value }))}
              className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-xs focus:border-primary focus:outline-none"
            />
          </div>
          <div>
            <label htmlFor="inline-phone" className="block text-xs font-semibold text-dark">Phone Number *</label>
            <input
              id="inline-phone"
              type="tel"
              value={form.phoneNumber}
              onChange={(e) => setForm((p) => ({ ...p, phoneNumber: e.target.value }))}
              className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-xs focus:border-primary focus:outline-none"
            />
          </div>
          <div className="sm:col-span-2">
            <Button type="submit" size="sm" disabled={saving}>
              {saving ? 'Saving...' : 'Save Personal Information'}
            </Button>
          </div>
        </form>
      ) : (
        <dl className="mt-5 grid grid-cols-1 gap-4 text-sm sm:grid-cols-2 lg:grid-cols-3">
          <div>
            <dt className="text-xs text-muted">Full Name</dt>
            <dd className="mt-1 font-semibold text-dark">{personal?.fullName}</dd>
          </div>
          <div>
            <dt className="text-xs text-muted">Email Address</dt>
            <dd className="mt-1 font-semibold text-dark">{personal?.email}</dd>
          </div>
          <div>
            <dt className="text-xs text-muted">Phone Number</dt>
            <dd className="mt-1 font-semibold text-dark">
              {personal?.phoneNumber}{' '}
              <span className="text-xs font-normal text-muted">
                ({personal?.phoneVerified ? 'Verified' : 'Unverified'})
              </span>
            </dd>
          </div>
          <div>
            <dt className="text-xs text-muted">Account Status</dt>
            <dd className="mt-1 font-semibold text-primary">{personal?.accountStatus}</dd>
          </div>
          <div>
            <dt className="text-xs text-muted">Assigned Roles</dt>
            <dd className="mt-1 font-semibold text-dark">{personal?.roles?.join(', ')}</dd>
          </div>
          <div>
            <dt className="text-xs text-muted">Last Login</dt>
            <dd className="mt-1 text-dark">
              {personal?.lastLoginAt ? new Date(personal.lastLoginAt).toLocaleString() : '—'}
            </dd>
          </div>
        </dl>
      )}
    </div>
  );
}
