import Breadcrumb from '../components/common/Breadcrumb';

export default function TermsAndConditions() {
  return (
    <div className="mx-auto max-w-4xl px-4 py-8 sm:px-6 lg:px-8">
      <Breadcrumb items={[{ label: 'Terms & Conditions' }]} />
      <div className="rounded-2xl border border-gray-200 bg-white p-6 sm:p-8 shadow-xs space-y-4">
        <h1 className="font-display text-3xl font-bold text-dark">
          Terms &amp; Conditions (Template)
        </h1>
        <p className="text-xs font-semibold uppercase tracking-wider text-muted">
          Placeholder wholesale marketplace terms — review with legal counsel before production deployment.
        </p>
        <p className="text-sm leading-relaxed text-gray-700">
          All wholesale vegetable prices, bulk pricing tiers, and stock figures displayed during
          Phase 4 represent catalogue preview estimates. Final prices, taxes, delivery fees, and
          stock allocation are recalculated and confirmed on the server when checkout becomes
          available.
        </p>
        <p className="text-sm leading-relaxed text-gray-700">
          Supplier and delivery partner accounts require administrator approval before accessing
          protected operational tools.
        </p>
      </div>
    </div>
  );
}
