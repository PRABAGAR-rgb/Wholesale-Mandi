import SeoHead from '../components/common/SeoHead';

export default function ShippingPolicy() {
  return (
    <section className="mx-auto max-w-4xl px-4 py-12 sm:px-6 lg:px-8">
      <SeoHead title="Shipping & Delivery Policy | Arun Wholesale Mandi" />
      <h1 className="font-display text-3xl font-bold text-primary">Shipping & Delivery Policy</h1>
      <p className="mt-2 rounded-lg bg-amber-50 px-3 py-2 text-xs font-medium text-amber-900">
        Draft Policy Template — Review and finalize exact dispatch cutoffs and freight zones with the Arun Wholesale Mandi operations team before public launch.
      </p>
      <div className="mt-6 space-y-4 text-sm leading-relaxed text-gray-700">
        <p>Wholesale orders are dispatched across serviceable pin codes within configured morning and afternoon delivery slots.</p>
        <p>Perishable vegetable dispatches require buyer OTP verification or authorized unloading signature upon arrival.</p>
      </div>
    </section>
  );
}
