import { AlertTriangle, RefreshCw } from 'lucide-react';

export default function ErrorState({
  title = 'Unable to load FreshBulk data',
  message = 'Please verify the FreshBulk backend API is running and try again.',
  onRetry,
  retryLabel = 'Try again',
}) {
  return (
    <div
      role="alert"
      className="rounded-2xl border border-red-200 bg-red-50/70 p-8 text-center"
    >
      <span className="mx-auto flex h-12 w-12 items-center justify-center rounded-2xl bg-white text-danger shadow-sm">
        <AlertTriangle className="h-6 w-6" aria-hidden="true" />
      </span>
      <h3 className="mt-4 font-display text-base font-bold text-dark">{title}</h3>
      <p className="mx-auto mt-1.5 max-w-lg text-sm text-gray-700">{message}</p>
      {onRetry && (
        <button
          type="button"
          onClick={onRetry}
          className="mt-5 inline-flex items-center gap-2 rounded-xl bg-primary px-4 py-2 text-sm font-semibold text-white transition hover:bg-primary-dark focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
        >
          <RefreshCw className="h-4 w-4" aria-hidden="true" />
          {retryLabel}
        </button>
      )}
    </div>
  );
}
