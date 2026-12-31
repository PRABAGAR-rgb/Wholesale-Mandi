export default function LoadingSkeleton({ variant = 'cards', count = 4 }) {
  if (variant === 'table') {
    return (
      <div className="space-y-3 rounded-2xl border border-gray-200 bg-white p-4" aria-busy="true">
        {Array.from({ length: count }).map((_, idx) => (
          <div key={idx} className="flex items-center justify-between gap-4 py-2">
            <div className="h-4 w-1/4 animate-pulse rounded bg-gray-200" />
            <div className="h-4 w-1/6 animate-pulse rounded bg-gray-200" />
            <div className="h-4 w-1/6 animate-pulse rounded bg-gray-200" />
            <div className="h-4 w-1/5 animate-pulse rounded bg-gray-200" />
          </div>
        ))}
      </div>
    );
  }

  if (variant === 'detail') {
    return (
      <div className="grid grid-cols-1 gap-8 lg:grid-cols-2" aria-busy="true">
        <div className="h-80 animate-pulse rounded-2xl bg-gray-200" />
        <div className="space-y-4">
          <div className="h-8 w-2/3 animate-pulse rounded bg-gray-200" />
          <div className="h-5 w-1/3 animate-pulse rounded bg-gray-200" />
          <div className="h-24 w-full animate-pulse rounded-xl bg-gray-200" />
          <div className="h-12 w-1/2 animate-pulse rounded-xl bg-gray-200" />
        </div>
      </div>
    );
  }

  return (
    <div
      className="grid grid-cols-1 gap-6 sm:grid-cols-2 lg:grid-cols-4"
      aria-busy="true"
      aria-label="Loading wholesale produce"
    >
      {Array.from({ length: count }).map((_, idx) => (
        <div
          key={idx}
          className="overflow-hidden rounded-2xl border border-gray-200 bg-white p-4 shadow-sm"
        >
          <div className="h-44 w-full animate-pulse rounded-xl bg-gray-200" />
          <div className="mt-4 h-4 w-1/2 animate-pulse rounded bg-gray-200" />
          <div className="mt-2 h-5 w-3/4 animate-pulse rounded bg-gray-200" />
          <div className="mt-4 flex items-center justify-between">
            <div className="h-6 w-20 animate-pulse rounded bg-gray-200" />
            <div className="h-9 w-24 animate-pulse rounded-xl bg-gray-200" />
          </div>
        </div>
      ))}
    </div>
  );
}
