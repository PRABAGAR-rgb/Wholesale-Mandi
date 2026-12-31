import {
  BadgeIndianRupee,
  Headphones,
  PackageCheck,
  ShieldCheck,
  Sprout,
  Truck,
} from 'lucide-react';
import { WHY_CHOOSE_FEATURES } from '../../constants';

const ICONS = {
  PackageCheck,
  BadgeIndianRupee,
  Sprout,
  ShieldCheck,
  Truck,
  Headphones,
};

export default function BenefitsSection() {
  return (
    <section className="mx-auto max-w-7xl px-4 py-12 sm:px-6 lg:px-8" aria-labelledby="benefits-heading">
      <div className="text-center">
        <span className="text-xs font-bold uppercase tracking-wider text-primary">
          Built For B2B Trade
        </span>
        <h2 id="benefits-heading" className="mt-1 font-display text-2xl font-bold text-dark sm:text-3xl">
          Why Choose FreshBulk
        </h2>
      </div>

      <div className="mt-8 grid grid-cols-1 gap-5 sm:grid-cols-2 lg:grid-cols-3">
        {WHY_CHOOSE_FEATURES.map((item) => {
          const IconComponent = ICONS[item.icon] || Sprout;
          return (
            <div
              key={item.title}
              className="rounded-2xl border border-gray-200 bg-white p-6 shadow-xs transition hover:border-emerald-200"
            >
              <span className="inline-flex h-11 w-11 items-center justify-center rounded-xl bg-mint-bg text-primary">
                <IconComponent className="h-5 w-5" aria-hidden="true" />
              </span>
              <h3 className="mt-4 font-display text-base font-bold text-dark">{item.title}</h3>
              <p className="mt-1.5 text-sm leading-relaxed text-muted">{item.description}</p>
            </div>
          );
        })}
      </div>
    </section>
  );
}
