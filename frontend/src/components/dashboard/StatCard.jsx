export default function StatCard({ title, value, subtitle, icon: Icon, tone = 'green' }) {
  const toneClasses = {
    green: 'bg-mint-bg text-primary',
    amber: 'bg-amber-50 text-accent',
    red: 'bg-red-50 text-danger',
    gray: 'bg-gray-100 text-dark',
  };

  return (
    <div className="rounded-2xl border border-gray-100 bg-white p-5 shadow-sm">
      <div className="flex items-start justify-between gap-3">
        <div>
          <p className="text-xs font-semibold uppercase tracking-wide text-muted">{title}</p>
          <p className="mt-2 font-display text-2xl font-bold text-dark sm:text-3xl">{value}</p>
          {subtitle && <p className="mt-1 text-xs text-muted">{subtitle}</p>}
        </div>
        {Icon && (
          <span
            className={`flex h-11 w-11 shrink-0 items-center justify-center rounded-xl ${
              toneClasses[tone] || toneClasses.green
            }`}
          >
            <Icon className="h-5 w-5" aria-hidden="true" />
          </span>
        )}
      </div>
    </div>
  );
}
