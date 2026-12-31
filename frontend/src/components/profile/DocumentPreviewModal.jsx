import { useEffect, useState } from 'react';
import { FileText, Loader2, ShieldCheck, X } from 'lucide-react';
import { documentService } from '../../services/documentService';

export default function DocumentPreviewModal({
  isOpen,
  documentItem,
  adminMode = false,
  onClose,
}) {
  const [objectUrl, setObjectUrl] = useState(null);
  const [mimeType, setMimeType] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');

  useEffect(() => {
    if (!isOpen || !documentItem?.id) {
      setObjectUrl(null);
      return;
    }

    let createdUrl = null;
    let active = true;
    setLoading(true);
    setError('');

    const loader = adminMode
      ? documentService.fetchAdminDocumentPreviewBlob(documentItem.id)
      : documentService.fetchOwnDocumentPreviewBlob(documentItem.id);

    loader
      .then(({ blob, contentType }) => {
        if (!active) return;
        createdUrl = URL.createObjectURL(blob);
        setObjectUrl(createdUrl);
        setMimeType(contentType || documentItem.contentType || '');
      })
      .catch((err) => {
        if (active) {
          setError(err?.message || 'Unable to load confidential document preview.');
        }
      })
      .finally(() => {
        if (active) setLoading(false);
      });

    return () => {
      active = false;
      if (createdUrl) {
        URL.revokeObjectURL(createdUrl);
      }
    };
  }, [isOpen, documentItem, adminMode]);

  if (!isOpen || !documentItem) return null;

  const isPdf = mimeType.includes('pdf') || documentItem.contentType?.includes('pdf');

  return (
    <div
      role="dialog"
      aria-modal="true"
      aria-labelledby="doc-preview-title"
      className="fixed inset-0 z-50 flex items-center justify-center bg-black/65 p-4 backdrop-blur-xs"
    >
      <div className="flex max-h-[90vh] w-full max-w-3xl flex-col rounded-2xl border border-gray-100 bg-white shadow-2xl">
        <div className="flex items-center justify-between border-b border-gray-100 px-5 py-4">
          <div className="flex items-center gap-2.5">
            <FileText className="h-5 w-5 text-primary" aria-hidden="true" />
            <div>
              <h3 id="doc-preview-title" className="font-display text-base font-bold text-dark">
                {documentItem.documentType?.replaceAll('_', ' ')} ({documentItem.documentSide})
              </h3>
              <p className="flex items-center gap-1 text-[11px] text-muted">
                <ShieldCheck className="h-3.5 w-3.5 text-secondary" />
                Authenticated session-only preview · No offline caching · {documentItem.maskedDocumentNumber || 'No number stored'}
              </p>
            </div>
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label="Close document preview"
            className="rounded-lg p-1.5 text-muted hover:bg-gray-100 hover:text-dark cursor-pointer"
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        <div className="flex-1 overflow-auto bg-gray-50 p-4">
          {loading ? (
            <div className="flex h-64 items-center justify-center gap-2 text-sm text-muted">
              <Loader2 className="h-5 w-5 animate-spin text-primary" />
              Decrypting confidential preview...
            </div>
          ) : error ? (
            <div className="rounded-xl bg-red-50 p-4 text-sm text-danger">{error}</div>
          ) : objectUrl ? (
            isPdf ? (
              <iframe
                title={`Preview of ${documentItem.documentType}`}
                src={objectUrl}
                className="h-[65vh] w-full rounded-xl border border-gray-200 bg-white"
              />
            ) : (
              <img
                src={objectUrl}
                alt={`${documentItem.documentType} ${documentItem.documentSide}`}
                className="mx-auto max-h-[65vh] rounded-xl border border-gray-200 bg-white object-contain shadow-xs"
              />
            )
          ) : null}
        </div>
      </div>
    </div>
  );
}
