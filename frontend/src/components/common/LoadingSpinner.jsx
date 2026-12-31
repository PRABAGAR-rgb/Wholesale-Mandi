import { Loader2 } from 'lucide-react';

export default function LoadingSpinner({ label = 'Loading...', size = 'md', className = '' }) {
  const iconSize = size === 'sm' ? 'h-4 w-4' : size === 'lg' ? 'h-8 w-8' : 'h-6 w-6';
  return (
    <div role="status" aria-live="polite" className={`inline-flex items-center gap-2.5 text-primary ${className}`}>
      <Loader2 className={`${iconSize} animate-spin`} aria-hidden="true" />
      <span className="text-sm font-medium text-muted">{label}</span>
    </div>
  );
}
