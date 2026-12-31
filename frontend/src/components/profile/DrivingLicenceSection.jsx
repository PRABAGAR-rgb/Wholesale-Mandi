import { useEffect, useState } from 'react';
import { AlertTriangle, Award, CheckCircle2 } from 'lucide-react';
import DocumentUploadCard from './DocumentUploadCard';
import Button from '../common/Button';
import { kycService } from '../../services/kycService';

const VEHICLE_CLASS_OPTIONS = ['MCWG', 'MCWOG', 'LMV', 'LMV-TR', 'TRANS', 'HMV', '3W-NT'];

export default function DrivingLicenceSection({
  drivingLicence,
  documents = [],
  required,
  onRefresh,
  onPreview,
}) {
  const [form, setForm] = useState({
    holderName: '',
    licenceNumber: '',
    issuingAuthority: '',
    issuingState: '',
    issueDate: '',
    expiryDate: '',
    authorizedVehicleClasses: ['LMV'],
  });
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');
  const [savedMsg, setSavedMsg] = useState('');

  useEffect(() => {
    if (drivingLicence) {
      setForm({
        holderName: drivingLicence.holderName || '',
        licenceNumber: '',
        issuingAuthority: drivingLicence.issuingAuthority || '',
        issuingState: drivingLicence.issuingState || '',
        issueDate: drivingLicence.issueDate || '',
        expiryDate: drivingLicence.expiryDate || '',
        authorizedVehicleClasses: drivingLicence.authorizedVehicleClasses?.length
          ? drivingLicence.authorizedVehicleClasses
          : ['LMV'],
      });
    }
  }, [drivingLicence]);

  const frontDoc = documents.find((d) => d.documentType === 'DRIVING_LICENCE' && d.documentSide === 'FRONT');
  const backDoc = documents.find((d) => d.documentType === 'DRIVING_LICENCE' && d.documentSide === 'BACK');

  const toggleClass = (cls) => {
    setForm((prev) => {
      const exists = prev.authorizedVehicleClasses.includes(cls);
      const next = exists
        ? prev.authorizedVehicleClasses.filter((c) => c !== cls)
        : [...prev.authorizedVehicleClasses, cls];
      return { ...prev, authorizedVehicleClasses: next };
    });
  };

  const handleSaveDetails = async (e) => {
    e.preventDefault();
    setError('');
    setSavedMsg('');
    if (!form.holderName.trim() || !form.licenceNumber.trim() || !form.issuingAuthority.trim() || !form.issuingState.trim()) {
      setError('Complete all required driving licence details, including licence number.');
      return;
    }
    if (!form.issueDate || !form.expiryDate || form.expiryDate <= form.issueDate) {
      setError('Driving licence expiry date must be after the issue date.');
      return;
    }
    if (form.authorizedVehicleClasses.length === 0) {
      setError('Select at least one authorized vehicle class from your licence.');
      return;
    }

    setSaving(true);
    try {
      await kycService.saveDrivingLicence({
        holderName: form.holderName.trim(),
        licenceNumber: form.licenceNumber.trim(),
        issuingAuthority: form.issuingAuthority.trim(),
        issuingState: form.issuingState.trim(),
        issueDate: form.issueDate,
        expiryDate: form.expiryDate,
        authorizedVehicleClasses: form.authorizedVehicleClasses,
      });
      setSavedMsg('Driving licence details saved cleanly (masked in display).');
      onRefresh?.();
    } catch (err) {
      setError(err?.message || 'Unable to save driving licence details.');
    } finally {
      setSaving(false);
    }
  };

  const expiryWarn = drivingLicence?.expiryWarningLevel;

  return (
    <div className="rounded-2xl border border-gray-100 bg-white p-6 shadow-sm space-y-5">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div className="flex items-center gap-2">
          <Award className="h-5 w-5 text-primary" aria-hidden="true" />
          <h2 className="font-display text-lg font-bold text-dark">Driving Licence Details</h2>
          <span className="rounded-full bg-mint-bg px-2.5 py-0.5 text-[11px] font-semibold text-primary">
            {required ? 'Required for Dispatch' : 'Optional'}
          </span>
        </div>
        {drivingLicence?.maskedLicenceNumber && (
          <span className="rounded-lg bg-surface px-3 py-1 font-mono text-xs font-bold text-dark">
            Licence: {drivingLicence.maskedLicenceNumber}
          </span>
        )}
      </div>

      {expiryWarn && expiryWarn !== 'NONE' && (
        <div className="flex items-center gap-2 rounded-xl border border-amber-200 bg-amber-50 p-3 text-xs font-semibold text-amber-800">
          <AlertTriangle className="h-4 w-4 shrink-0" />
          <span>
            {expiryWarn === 'EXPIRED'
              ? 'Your driving licence has expired. New delivery assignments are paused until renewed.'
              : `Your driving licence expires in ${drivingLicence.daysUntilExpiry} day(s) (${drivingLicence.expiryDate}). Please renew soon.`}
          </span>
        </div>
      )}

      <form onSubmit={handleSaveDetails} className="space-y-4">
        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-3">
          <div>
            <label htmlFor="dl-holder" className="block text-xs font-semibold text-dark">Licence Holder Name *</label>
            <input
              id="dl-holder"
              type="text"
              value={form.holderName}
              onChange={(e) => setForm((p) => ({ ...p, holderName: e.target.value }))}
              className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-xs focus:border-primary focus:outline-none"
            />
          </div>
          <div>
            <label htmlFor="dl-number" className="block text-xs font-semibold text-dark">Driving Licence Number *</label>
            <input
              id="dl-number"
              type="text"
              value={form.licenceNumber}
              onChange={(e) => setForm((p) => ({ ...p, licenceNumber: e.target.value.toUpperCase() }))}
              placeholder={drivingLicence?.maskedLicenceNumber || 'e.g. TN01 20190012345'}
              className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 font-mono text-xs uppercase focus:border-primary focus:outline-none"
            />
          </div>
          <div>
            <label htmlFor="dl-authority" className="block text-xs font-semibold text-dark">Issuing Authority *</label>
            <input
              id="dl-authority"
              type="text"
              value={form.issuingAuthority}
              onChange={(e) => setForm((p) => ({ ...p, issuingAuthority: e.target.value }))}
              placeholder="e.g. RTO Chennai Central"
              className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-xs focus:border-primary focus:outline-none"
            />
          </div>
          <div>
            <label htmlFor="dl-state" className="block text-xs font-semibold text-dark">Issuing State *</label>
            <input
              id="dl-state"
              type="text"
              value={form.issuingState}
              onChange={(e) => setForm((p) => ({ ...p, issuingState: e.target.value }))}
              placeholder="e.g. Tamil Nadu"
              className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-xs focus:border-primary focus:outline-none"
            />
          </div>
          <div>
            <label htmlFor="dl-issue-date" className="block text-xs font-semibold text-dark">Issue Date *</label>
            <input
              id="dl-issue-date"
              type="date"
              value={form.issueDate}
              onChange={(e) => setForm((p) => ({ ...p, issueDate: e.target.value }))}
              className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-xs focus:border-primary focus:outline-none"
            />
          </div>
          <div>
            <label htmlFor="dl-expiry-date" className="block text-xs font-semibold text-dark">Expiry Date *</label>
            <input
              id="dl-expiry-date"
              type="date"
              value={form.expiryDate}
              onChange={(e) => setForm((p) => ({ ...p, expiryDate: e.target.value }))}
              className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-xs focus:border-primary focus:outline-none"
            />
          </div>
        </div>

        <div>
          <p className="text-xs font-semibold text-dark">Authorized Vehicle Classes *</p>
          <div className="mt-2 flex flex-wrap gap-2">
            {VEHICLE_CLASS_OPTIONS.map((cls) => {
              const checked = form.authorizedVehicleClasses.includes(cls);
              return (
                <button
                  key={cls}
                  type="button"
                  onClick={() => toggleClass(cls)}
                  className={`rounded-lg border px-2.5 py-1 text-xs font-semibold transition cursor-pointer ${
                    checked
                      ? 'border-primary bg-primary text-white'
                      : 'border-gray-200 bg-surface text-dark hover:bg-mint-bg'
                  }`}
                >
                  {cls}
                </button>
              );
            })}
          </div>
        </div>

        {error && <p role="alert" className="rounded-xl bg-red-50 px-3 py-2 text-xs font-medium text-danger">{error}</p>}
        {savedMsg && (
          <p className="flex items-center gap-1.5 rounded-xl bg-mint-bg px-3 py-2 text-xs font-medium text-primary">
            <CheckCircle2 className="h-4 w-4 text-secondary" />
            {savedMsg}
          </p>
        )}

        <Button type="submit" size="sm" disabled={saving}>
          {saving ? 'Saving Licence...' : 'Save Driving Licence Details'}
        </Button>
      </form>

      <div className="grid grid-cols-1 gap-4 pt-2 md:grid-cols-2">
        <DocumentUploadCard
          title="Driving Licence – Front Side"
          documentType="DRIVING_LICENCE"
          documentSide="FRONT"
          existingDoc={frontDoc}
          extraFields={{
            documentHolderName: form.holderName.trim() || undefined,
            documentNumber: form.licenceNumber.trim() || undefined,
            issueDate: form.issueDate || undefined,
            expiryDate: form.expiryDate || undefined,
          }}
          onUploaded={() => onRefresh?.()}
          onPreview={onPreview}
        />
        <DocumentUploadCard
          title="Driving Licence – Back Side (If Applicable)"
          documentType="DRIVING_LICENCE"
          documentSide="BACK"
          existingDoc={backDoc}
          extraFields={{
            documentHolderName: form.holderName.trim() || undefined,
            documentNumber: form.licenceNumber.trim() || undefined,
            issueDate: form.issueDate || undefined,
            expiryDate: form.expiryDate || undefined,
          }}
          onUploaded={() => onRefresh?.()}
          onPreview={onPreview}
        />
      </div>
    </div>
  );
}
