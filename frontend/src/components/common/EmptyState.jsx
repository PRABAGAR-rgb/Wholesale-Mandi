import { Inbox } from 'lucide-react';

export default function EmptyState({ icon, title, description, action }) {
  const IconComponent = icon || Inbox;

  return (
    <div className="rounded-2xl border border-dashed border-emerald-200 bg-mint-bg/40 p-10 text-center">
      <span className="mx-auto flex h-12 w-12 items-center justify-center rounded-2xl bg-white text-primary shadow-sm">
        <IconComponent className="h-6 w-6" aria-hidden="true" />
      </span>
      <h3 className="mt-4 font-display text-base font-bold text-dark">{title}</h3>
      {description && <p className="mx-auto mt-1.5 max-w-md text-sm text-muted">{description}</p>}
      {action && <div className="mt-5">{action}</div>}
    </div>
  );
}
