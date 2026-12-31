import { Info, Mail, MapPin, Phone } from 'lucide-react';

export default function Contact() {
  return (
    <div className="mx-auto max-w-5xl px-4 py-12 sm:px-6 lg:px-8">
      <span className="text-xs font-semibold uppercase tracking-wider text-primary">
        Customer Support
      </span>
      <h1 className="mt-1 font-display text-3xl font-bold text-dark">
        Contact FreshBulk
      </h1>
      <p className="mt-2 max-w-2xl text-sm text-muted sm:text-base">
        Support channels and inquiry workflows are being prepared as part of the
        FreshBulk wholesale platform foundation.
      </p>

      <div className="mt-5 flex items-start gap-2.5 rounded-2xl border border-amber-200 bg-amber-50 px-4 py-3 text-xs text-amber-900 sm:text-sm">
        <Info className="mt-0.5 h-4 w-4 shrink-0 text-accent" aria-hidden="true" />
        <p>
          <strong>Phase 1 Notice:</strong> Contact details below are
          placeholders, and inquiry form submission / email notifications will
          be enabled in a future phase.
        </p>
      </div>

      <div className="mt-8 grid grid-cols-1 gap-8 md:grid-cols-2">
        <div className="space-y-4 rounded-2xl border border-gray-100 bg-mint-bg/40 p-6">
          <h2 className="font-display text-lg font-bold text-dark">
            Wholesale Desk (Placeholders)
          </h2>
          <div className="flex items-start gap-3 text-sm text-dark">
            <MapPin className="mt-0.5 h-5 w-5 shrink-0 text-primary" aria-hidden="true" />
            <div>
              <p className="font-semibold">Mandi Distribution Center</p>
              <p className="text-muted">Address placeholder — configure before production</p>
            </div>
          </div>
          <div className="flex items-start gap-3 text-sm text-dark">
            <Phone className="mt-0.5 h-5 w-5 shrink-0 text-primary" aria-hidden="true" />
            <div>
              <p className="font-semibold">Wholesale Support Line</p>
              <p className="text-muted">+91 (000) 000-0000 (Placeholder)</p>
            </div>
          </div>
          <div className="flex items-start gap-3 text-sm text-dark">
            <Mail className="mt-0.5 h-5 w-5 shrink-0 text-primary" aria-hidden="true" />
            <div>
              <p className="font-semibold">Support Email</p>
              <p className="text-muted">support@freshbulk.example (Placeholder)</p>
            </div>
          </div>
        </div>

        <form
          onSubmit={(e) => e.preventDefault()}
          className="space-y-4 rounded-2xl border border-gray-100 bg-white p-6 shadow-sm"
        >
          <h2 className="font-display text-lg font-bold text-dark">
            Inquiry Form Preview
          </h2>
          <div>
            <label htmlFor="contact-name" className="block text-xs font-semibold text-dark">
              Business / Contact Name
            </label>
            <input
              id="contact-name"
              type="text"
              disabled
              placeholder="Available in a future phase"
              className="mt-1.5 w-full rounded-xl border border-gray-200 bg-gray-50 px-3.5 py-2.5 text-sm text-muted"
            />
          </div>
          <div>
            <label htmlFor="contact-message" className="block text-xs font-semibold text-dark">
              Wholesale Inquiry Details
            </label>
            <textarea
              id="contact-message"
              rows={3}
              disabled
              placeholder="Inquiry submission and notifications coming in a future phase"
              className="mt-1.5 w-full rounded-xl border border-gray-200 bg-gray-50 px-3.5 py-2.5 text-sm text-muted"
            />
          </div>
          <button
            type="button"
            disabled
            className="w-full rounded-xl bg-gray-200 px-4 py-2.5 text-sm font-semibold text-gray-500 cursor-not-allowed"
          >
            Submit Inquiry (Coming in Future Phase)
          </button>
        </form>
      </div>
    </div>
  );
}
