import { Database, RefreshCw, Server, WifiOff } from 'lucide-react';
import { useBackendHealth } from '../../hooks/useBackendHealth';

/**
 * Development-only backend and MySQL connectivity indicator.
 * Renders only in Vite development mode and reflects live GET /api/v1/health responses.
 */
export default function BackendStatusBadge() {
  const isDev = import.meta.env.DEV;
  const { loading, backendReachable, databaseConnected, statusText, message, refresh } =
    useBackendHealth(isDev);

  if (!isDev) {
    return null;
  }

  let badgeStyle = 'border-gray-200 bg-white text-dark';
  let Icon = Server;
  let dotColor = 'bg-amber-400';

  if (loading) {
    badgeStyle = 'border-amber-200 bg-amber-50 text-amber-900';
    dotColor = 'bg-amber-500 animate-pulse';
  } else if (backendReachable && databaseConnected) {
    badgeStyle = 'border-emerald-200 bg-emerald-50 text-emerald-900';
    Icon = Database;
    dotColor = 'bg-secondary';
  } else if (backendReachable) {
    badgeStyle = 'border-amber-200 bg-amber-50 text-amber-900';
    Icon = Server;
    dotColor = 'bg-accent';
  } else {
    badgeStyle = 'border-red-200 bg-red-50 text-red-900';
    Icon = WifiOff;
    dotColor = 'bg-danger';
  }

  return (
    <div
      className="fixed bottom-4 right-4 z-50 max-w-xs"
      aria-live="polite"
      title={message || statusText}
    >
      <div
        className={`flex items-center gap-2.5 rounded-full border px-3.5 py-2 text-xs font-medium shadow-md ${badgeStyle}`}
      >
        <span className={`h-2.5 w-2.5 shrink-0 rounded-full ${dotColor}`} aria-hidden="true" />
        <Icon className="h-3.5 w-3.5 shrink-0" aria-hidden="true" />
        <span className="truncate">
          {loading ? 'Checking connection' : statusText}
        </span>
        <button
          type="button"
          onClick={refresh}
          disabled={loading}
          aria-label="Refresh backend connection status"
          className="ml-1 rounded-full p-1 transition hover:bg-black/5 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary disabled:opacity-50 cursor-pointer"
        >
          <RefreshCw className={`h-3.5 w-3.5 ${loading ? 'animate-spin' : ''}`} aria-hidden="true" />
        </button>
      </div>
    </div>
  );
}
