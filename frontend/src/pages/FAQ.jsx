import { Link } from 'react-router-dom';
import Breadcrumb from '../components/common/Breadcrumb';
import { ROUTES } from '../constants/routes';

const FAQS = [
  {
    q: 'Who can buy wholesale vegetables on FreshBulk?',
    a: 'FreshBulk is designed for hotels, restaurants, retailers, supermarkets, vegetable vendors, catering businesses, and commercial buyers.',
  },
  {
    q: 'How do minimum order quantities and bulk pricing tiers work?',
    a: 'Each listing specifies a base selling unit (such as kg, bag, crate, or bunch), minimum order quantity, and step increment. Higher volume brackets automatically preview lower per-unit bulk rates where configured.',
  },
  {
    q: 'Are Market Prices live external APMC mandi feeds?',
    a: 'No. In Phase 4, the Market Prices page displays FreshBulk’s internal catalogue rates and recorded historical updates using demonstration data. Live external market integration is planned for later phases.',
  },
  {
    q: 'When will online checkout, inventory reservation, and invoicing be available?',
    a: 'Persistent server-side carts, live stock reservation, checkout, GST invoicing, and delivery tracking will be implemented in Phases 6 and 7.',
  },
];

export default function FAQ() {
  return (
    <div className="mx-auto max-w-4xl px-4 py-8 sm:px-6 lg:px-8">
      <Breadcrumb items={[{ label: 'FAQ' }]} />
      <h1 className="font-display text-3xl font-bold text-dark">Frequently Asked Questions</h1>
      <p className="mt-2 text-sm text-muted">
        Answers about wholesale ordering rules, catalogue rates, and upcoming platform modules.
      </p>

      <div className="mt-8 space-y-4">
        {FAQS.map((item) => (
          <div key={item.q} className="rounded-2xl border border-gray-200 bg-white p-6 shadow-xs">
            <h2 className="font-display text-base font-bold text-dark">{item.q}</h2>
            <p className="mt-2 text-sm leading-relaxed text-gray-700">{item.a}</p>
          </div>
        ))}
      </div>

      <div className="mt-8 rounded-2xl bg-mint-bg p-6 text-sm text-primary-dark">
        Still have questions?{' '}
        <Link to={ROUTES.CONTACT} className="font-bold underline">
          Contact FreshBulk Support
        </Link>
        .
      </div>
    </div>
  );
}
