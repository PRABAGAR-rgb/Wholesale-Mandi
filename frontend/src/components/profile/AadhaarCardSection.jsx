import { useState } from 'react';
import { IdCard, Lock } from 'lucide-react';
import DocumentUploadCard from './DocumentUploadCard';

export default function AadhaarCardSection({ documents = [], required, onRefresh, onPreview }) {
  const [useAltId, setUseAltId] = useState(
    () => documents.some((d) => d.documentType === 'ALT_GOVERNMENT_ID')
  );
  const [holderName, setHolderName] = useState('');
  const [last4Digits, setLast4Digits] = useState('');

  const frontAadhaar = documents.find((d) => d.documentType === 'AADHAAR_CARD' && d.documentSide === 'FRONT');
  const backAadhaar = documents.find((d) => d.documentType === 'AADHAAR_CARD' && d.documentSide === 'BACK');
  const altDoc = documents.find((d) => d.documentType === 'ALT_GOVERNMENT_ID');

  const validateLast4 = () => {
    if (!useAltId && !frontAadhaar && !/^\d{4}$/.test(last4Digits.trim())) {
      return 'Enter only the last 4 numeric digits of your masked Aadhaar before uploading.';
    }
    if (!useAltId && last4Digits && !/^\d{4}$/.test(last4Digits.trim())) {
      return 'Last 4 Aadhaar digits must be exactly 4 numeric digits.';
    }
    return null;
  };

  return (
    <div className="rounded-2xl border border-gray-100 bg-white p-6 shadow-sm space-y-4">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <div className="flex items-center gap-2">
            <IdCard className="h-5 w-5 text-primary" aria-hidden="true" />
            <h2 className="font-display text-lg font-bold text-dark">
              Aadhaar Card / Identity Details
            </h2>
            <span className="rounded-full bg-mint-bg px-2.5 py-0.5 text-[11px] font-semibold text-primary">
              {required ? 'Required (Masked Aadhaar or Alt Govt ID)' : 'Optional'}
            </span>
          </div>
          <p className="mt-1 text-xs text-muted">
            Displayed identifier:{' '}
            <strong className="font-mono text-dark">
              {frontAadhaar?.maskedDocumentNumber || (last4Digits ? `XXXX XXXX ${last4Digits}` : 'XXXX XXXX ____')}
            </strong>
            . Full 12-digit Aadhaar numbers, biometrics, and Aadhaar OTPs are never collected or stored.
          </p>
        </div>

        <label className="inline-flex items-center gap-2 rounded-xl border border-gray-200 bg-surface px-3 py-1.5 text-xs font-medium text-dark cursor-pointer">
          <input
            type="checkbox"
            checked={useAltId}
            onChange={(e) => setUseAltId(e.target.checked)}
            className="accent-primary"
          />
          Use alternative govt ID instead
        </label>
      </div>

      <div className="flex items-start gap-2 rounded-xl border border-emerald-100 bg-mint-bg/40 p-3 text-xs text-muted">
        <Lock className="mt-0.5 h-4 w-4 shrink-0 text-primary" />
        <span>
          <strong>Privacy Notice:</strong> Prefer uploading a <strong>masked Aadhaar</strong> (first 8 digits hidden) or an approved alternative government ID (Voter ID / Passport). Access is restricted to you and authorized FreshBulk reviewers; files are encrypted at rest and retained only for legal and onboarding policy compliance. Visual review does not constitute UIDAI verification.
        </span>
      </div>

      {!useAltId ? (
        <>
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <div>
              <label htmlFor="aadhaar-holder-name" className="block text-xs font-semibold text-dark">
                Name as on Masked Document (Optional)
              </label>
              <input
                id="aadhaar-holder-name"
                type="text"
                value={holderName}
                onChange={(e) => setHolderName(e.target.value)}
                placeholder={frontAadhaar?.documentHolderName || 'Full name on card'}
                className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-xs focus:border-primary focus:outline-none"
              />
            </div>
            <div>
              <label htmlFor="aadhaar-last4" className="block text-xs font-semibold text-dark">
                Last 4 Digits Only (Stored as XXXX XXXX 1234)
              </label>
              <input
                id="aadhaar-last4"
                type="text"
                inputMode="numeric"
                maxLength={4}
                value={last4Digits}
                onChange={(e) => setLast4Digits(e.target.value.replace(/\D/g, '').slice(0, 4))}
                placeholder="e.g. 1234"
                className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 font-mono text-xs focus:border-primary focus:outline-none"
              />
            </div>
          </div>

          <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
            <DocumentUploadCard
              title="Masked Aadhaar – Front Side"
              documentType="AADHAAR_CARD"
              documentSide="FRONT"
              existingDoc={frontAadhaar}
              extraFields={{
                documentHolderName: holderName.trim() || undefined,
                documentNumber: last4Digits.trim() || undefined,
              }}
              onValidateBeforeUpload={validateLast4}
              onUploaded={() => onRefresh?.()}
              onPreview={onPreview}
            />
            <DocumentUploadCard
              title="Masked Aadhaar – Back Side (If Applicable)"
              documentType="AADHAAR_CARD"
              documentSide="BACK"
              existingDoc={backAadhaar}
              extraFields={{
                documentHolderName: holderName.trim() || undefined,
                documentNumber: last4Digits.trim() || undefined,
              }}
              onUploaded={() => onRefresh?.()}
              onPreview={onPreview}
            />
          </div>
        </>
      ) : (
        <DocumentUploadCard
          title="Alternative Government Identity Document"
          documentType="ALT_GOVERNMENT_ID"
          documentSide="SINGLE"
          existingDoc={altDoc}
          extraFields={{ documentHolderName: holderName.trim() || undefined }}
          onUploaded={() => onRefresh?.()}
          onPreview={onPreview}
        />
      )}
    </div>
  );
}
