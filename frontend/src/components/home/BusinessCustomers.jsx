import { Building2 } from 'lucide-react';
import { BUSINESS_CUSTOMERS } from '../../constants';

export default function BusinessCustomers() {
  return (
    <section className="mx-auto max-w-7xl px-4 py-12 sm:px-6 lg:px-8" aria-labelledby="customers-heading">
      <div className="text-center">
        <span className="text-xs font-bold uppercase tracking-wider text-primary">
          Wholesale Buyers
        </span>
        <h2 id="customers-heading" className="mt-1 font-display text-2xl font-bold text-dark sm:text-3xl">
          Who Shops With FreshBulk
        </h2>
      </div>

      <div className="mt-8 grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-3">
        {BUSINESS_CUSTOMERS.map((cust) => (
          <div
            key={cust.title}
            className="flex items-start gap-3.5 rounded-2xl border border-gray-200 bg-white p-5 shadow-xs"
          >
            <span className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl bg-mint-bg text-primary">
              <Building2 className="h-5 w-5" aria-hidden="true" />
            </span>
            <div>
              <h3 className="font-display text-base font-bold text-dark">{cust.title}</h3>
              <p className="mt-1 text-xs leading-relaxed text-muted">{cust.description}</p>
            </div>
          </div>
        ))}
      </div>
    </section>
  );
}
