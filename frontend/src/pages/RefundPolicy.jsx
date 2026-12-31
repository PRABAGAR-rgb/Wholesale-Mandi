import SeoHead from '../components/common/SeoHead';

export default function RefundPolicy() {
  return (
    <section className="mx-auto max-w-4xl px-4 py-12 sm:px-6 lg:px-8">
      <SeoHead title="Cancellation & Refund Policy | Arun Wholesale Mandi" />
      <h1 className="font-display text-3xl font-bold text-primary">Cancellation, Return & Refund Policy</h1>
      <p className="mt-2 rounded-lg bg-amber-50 px-3 py-2 text-xs font-medium text-amber-900">
        Draft Policy Template — Subject to final approval by the business owner before commercial activation.
      </p>
      <div className="mt-6 space-y-4 text-sm leading-relaxed text-gray-700">
        <p>Customers may cancel pending orders prior to dispatch directly from My Orders. Once dispatched, perishable produce returns must be requested within the configured inspection window upon delivery.</p>
        <p>Approved refunds for online payments are processed cleanly via Razorpay and linked to GST Credit Notes where applicable.</p>
      </div>
    </section>
  );
}
