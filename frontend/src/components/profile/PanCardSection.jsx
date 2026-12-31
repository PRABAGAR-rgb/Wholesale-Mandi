import { useState } from 'react';
import { CreditCard } from 'lucide-react';
import DocumentUploadCard from './DocumentUploadCard';

const PAN_REGEX = /^[A-Z]{5}[0-9]{4}[A-Z]$/;

export default function PanCardSection({ documents = [], required, onRefresh, onPreview }) {
  const [holderName, setHolderName] = useState('');
  const [panNumber, setPanNumber] = useState('');

  const panDoc = documents.find((d) => d.documentType === 'PAN_CARD');

  const validatePan = () => {
    const clean = panNumber.trim().toUpperCase();
    if (!panDoc && !clean) {
      return 'Enter your PAN card number (format AAAAA9999A) before uploading.';
    }
    if (clean && !PAN_REGEX.test(clean)) {
      return 'PAN number must match format AAAAA9999A (5 letters, 4 digits, 1 letter).';
    }
    return null;
  };

  return (
    <div className="rounded-2xl border border-gray-100 bg-white p-6 shadow-sm space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div className="flex items-center gap-2">
          <CreditCard className="h-5 w-5 text-primary" aria-hidden="true" />
          <h2 className="font-display text-lg font-bold text-dark">PAN Card Details</h2>
          <span className="rounded-full bg-mint-bg px-2.5 py-0.5 text-[11px] font-semibold text-primary">
            {required ? 'Required for Payout/Tax Policy' : 'Optional (Required Only for Tax/Payouts)'}
          </span>
        </div>
        {panDoc?.maskedDocumentNumber && (
          <span className="rounded-lg bg-surface px-3 py-1 font-mono text-xs font-bold text-dark">
            Masked PAN: {panDoc.maskedDocumentNumber}
          </span>
        )}
      </div>

      <p className="text-xs text-muted">
        PAN values are encrypted at rest with AES-256-GCM and always masked in profile responses. Format validation checks syntax only and is not official NSDL/Income Tax portal verification.
      </p>

      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
        <div>
          <label htmlFor="pan-holder-name" className="block text-xs font-semibold text-dark">
            PAN Cardholder Name
          </label>
          <input
            id="pan-holder-name"
            type="text"
            value={holderName}
            onChange={(e) => setHolderName(e.target.value)}
            placeholder={panDoc?.documentHolderName || 'Name printed on PAN card'}
            className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-xs focus:border-primary focus:outline-none"
          />
        </div>
        <div>
          <label htmlFor="pan-number-input" className="block text-xs font-semibold text-dark">
            PAN Number (Auto-Uppercased)
          </label>
          <input
            id="pan-number-input"
            type="text"
            maxLength={10}
            value={panNumber}
            onChange={(e) => setPanNumber(e.target.value.toUpperCase().replace(/[^A-Z0-9]/g, '').slice(0, 10))}
            placeholder="ABCDE1234F"
            className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 font-mono text-xs uppercase focus:border-primary focus:outline-none"
          />
        </div>
      </div>

      <DocumentUploadCard
        title="PAN Card Photo / PDF"
        documentType="PAN_CARD"
        documentSide="SINGLE"
        existingDoc={panDoc}
        extraFields={{
          documentHolderName: holderName.trim() || undefined,
          documentNumber: panNumber.trim().toUpperCase() || undefined,
        }}
        onValidateBeforeUpload={validatePan}
        onUploaded={() => onRefresh?.()}
        onPreview={onPreview}
      />
    </div>
  );
}
