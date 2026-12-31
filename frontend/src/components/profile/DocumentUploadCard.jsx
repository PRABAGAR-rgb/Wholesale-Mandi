import { useRef, useState } from 'react';
import { AlertTriangle, Eye, RefreshCw, Trash2, UploadCloud } from 'lucide-react';
import DocumentStatusBadge from './DocumentStatusBadge';
import { documentService } from '../../services/documentService';

const ALLOWED_DOC_TYPES = ['image/jpeg', 'image/jpg', 'image/png', 'image/webp', 'application/pdf'];
const MAX_DOC_BYTES = 10 * 1024 * 1024;

export default function DocumentUploadCard({
  title,
  documentType,
  documentSide = 'SINGLE',
  existingDoc,
  extraFields,
  onUploaded,
  onPreview,
  onValidateBeforeUpload,
}) {
  const inputRef = useRef(null);
  const [dragging, setDragging] = useState(false);
  const [uploading, setUploading] = useState(false);
  const [progress, setProgress] = useState(0);
  const [error, setError] = useState('');

  const handleSelectedFile = async (file) => {
    setError('');
    if (!file) return;
    if (!ALLOWED_DOC_TYPES.includes(file.type)) {
      setError('Unsupported file format. Accepted: JPG, JPEG, PNG, WEBP, or PDF.');
      return;
    }
    if (file.size > MAX_DOC_BYTES) {
      setError('File exceeds maximum allowed 10 MB size.');
      return;
    }
    if (onValidateBeforeUpload) {
      const validationError = onValidateBeforeUpload();
      if (validationError) {
        setError(validationError);
        return;
      }
    }

    setUploading(true);
    setProgress(0);
    try {
      const payload = {
        documentType,
        documentSide,
        ...(extraFields || {}),
        file,
      };
      const saved = existingDoc?.id
        ? await documentService.replaceDocument(existingDoc.id, payload, (evt) => {
            if (evt.total) setProgress(Math.round((evt.loaded * 100) / evt.total));
          })
        : await documentService.uploadDocument(payload, (evt) => {
            if (evt.total) setProgress(Math.round((evt.loaded * 100) / evt.total));
          });
      onUploaded?.(saved);
    } catch (err) {
      setError(err?.message || 'Unable to upload confidential document.');
    } finally {
      setUploading(false);
      setProgress(0);
      if (inputRef.current) inputRef.current.value = '';
    }
  };

  const handleDeleteDraft = async () => {
    if (!existingDoc?.id) return;
    setError('');
    try {
      await documentService.deleteDocument(existingDoc.id);
      onUploaded?.(null);
    } catch (err) {
      setError(err?.message || 'Unable to remove document.');
    }
  };

  const canDelete = existingDoc && ['DRAFT', 'REJECTED', 'REPLACEMENT_REQUIRED'].includes(existingDoc.verificationStatus);

  return (
    <div
      onDragOver={(e) => {
        e.preventDefault();
        setDragging(true);
      }}
      onDragLeave={() => setDragging(false)}
      onDrop={(e) => {
        e.preventDefault();
        setDragging(false);
        handleSelectedFile(e.dataTransfer.files?.[0]);
      }}
      className={`rounded-xl border p-4 transition ${
        dragging ? 'border-primary bg-mint-bg/60' : 'border-gray-200 bg-surface/60'
      }`}
    >
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div>
          <p className="text-xs font-bold text-dark">{title}</p>
          <p className="text-[11px] text-muted">
            {existingDoc
              ? `${existingDoc.originalFilenameSanitized || 'Uploaded document'} · ${Math.max(1, Math.round((existingDoc.fileSize || 0) / 1024))} KB`
              : 'Drag & drop or choose JPG, PNG, WEBP, or PDF (max 10 MB)'}
          </p>
        </div>
        <DocumentStatusBadge status={existingDoc?.verificationStatus || 'NOT_SUBMITTED'} />
      </div>

      {existingDoc?.maskedDocumentNumber && (
        <p className="mt-2 text-xs text-dark">
          Identifier: <span className="font-mono font-semibold">{existingDoc.maskedDocumentNumber}</span>
        </p>
      )}

      {existingDoc?.rejectionReason && (
        <div className="mt-2.5 flex items-start gap-2 rounded-lg border border-red-200 bg-red-50 p-2.5 text-xs text-danger">
          <AlertTriangle className="mt-0.5 h-4 w-4 shrink-0" />
          <span>
            <strong>Reviewer Feedback:</strong> {existingDoc.rejectionReason}
          </span>
        </div>
      )}

      {existingDoc?.expiryWarningLevel && existingDoc.expiryWarningLevel !== 'NONE' && (
        <p className="mt-2 rounded-lg bg-amber-50 px-2.5 py-1.5 text-xs font-semibold text-amber-800">
          {existingDoc.expiryWarningLevel === 'EXPIRED'
            ? 'This document has expired. Please upload a valid replacement.'
            : `Document expiring in ${existingDoc.daysUntilExpiry} day(s).`}
        </p>
      )}

      {uploading && (
        <div className="mt-3">
          <div className="h-1.5 w-full overflow-hidden rounded-full bg-gray-200">
            <div className="h-full bg-primary transition-all" style={{ width: `${Math.max(15, progress)}%` }} />
          </div>
          <p className="mt-1 text-[11px] text-muted">Encrypting &amp; uploading... {progress}%</p>
        </div>
      )}

      {error && (
        <p role="alert" className="mt-2.5 rounded-lg bg-red-50 px-2.5 py-1.5 text-xs font-medium text-danger">
          {error}
        </p>
      )}

      <div className="mt-3 flex flex-wrap gap-2">
        <input
          ref={inputRef}
          type="file"
          accept="image/jpeg,image/jpg,image/png,image/webp,application/pdf"
          onChange={(e) => handleSelectedFile(e.target.files?.[0])}
          className="hidden"
          aria-label={`Upload file for ${title}`}
        />
        <button
          type="button"
          disabled={uploading}
          onClick={() => inputRef.current?.click()}
          className="inline-flex items-center gap-1.5 rounded-lg bg-white border border-gray-200 px-3 py-1.5 text-xs font-semibold text-dark hover:bg-mint-bg hover:text-primary disabled:opacity-50 cursor-pointer"
        >
          {existingDoc ? <RefreshCw className="h-3.5 w-3.5" /> : <UploadCloud className="h-3.5 w-3.5" />}
          {existingDoc ? 'Replace Document' : 'Upload File'}
        </button>

        {existingDoc && (
          <button
            type="button"
            onClick={() => onPreview?.(existingDoc)}
            className="inline-flex items-center gap-1.5 rounded-lg border border-emerald-200 bg-mint-bg px-3 py-1.5 text-xs font-semibold text-primary hover:bg-emerald-100 cursor-pointer"
          >
            <Eye className="h-3.5 w-3.5" />
            Preview
          </button>
        )}

        {canDelete && (
          <button
            type="button"
            onClick={handleDeleteDraft}
            className="inline-flex items-center gap-1.5 rounded-lg border border-red-200 bg-red-50 px-3 py-1.5 text-xs font-semibold text-danger hover:bg-red-100 cursor-pointer"
          >
            <Trash2 className="h-3.5 w-3.5" />
            Remove
          </button>
        )}
      </div>
    </div>
  );
}
