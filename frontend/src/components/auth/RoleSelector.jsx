import { Link } from 'react-router-dom';
import { ArrowRight, Check, ShoppingBag, Sprout, Truck } from 'lucide-react';
import { ROUTES } from '../../constants/routes';

const ACCOUNT_CARDS = [
  {
    id: 'customer',
    title: 'Buy Vegetables',
    subtitle: 'For retailers, hotels, restaurants, supermarkets & caterers',
    buttonLabel: 'Register as Customer',
    to: ROUTES.REGISTER_CUSTOMER,
    icon: ShoppingBag,
    benefits: [
      'Instant activation after email verification',
      'Save business & warehouse delivery addresses',
      'Access B2B wholesale buyer dashboard',
    ],
  },
  {
    id: 'supplier',
    title: 'Sell Vegetables',
    subtitle: 'For farmers, mandi wholesalers & produce suppliers',
    buttonLabel: 'Register as Supplier',
    to: ROUTES.REGISTER_SUPPLIER,
    icon: Sprout,
    benefits: [
      'Dedicated supplier onboarding & verification',
      'Manage farm & mandi business profile',
      'Prepared for product, inventory & bulk pricing modules',
    ],
  },
  {
    id: 'delivery',
    title: 'Deliver Orders',
    subtitle: 'For delivery staff & wholesale logistics partners',
    buttonLabel: 'Register as Delivery Partner',
    to: ROUTES.REGISTER_DELIVERY,
    icon: Truck,
    benefits: [
      'Register vehicle type & registration details',
      'Admin verification for trusted fleet onboarding',
      'Dedicated delivery partner dashboard',
    ],
  },
];

export default function RoleSelector() {
  return (
    <div className="grid grid-cols-1 gap-6 md:grid-cols-3">
      {ACCOUNT_CARDS.map((card) => {
        const Icon = card.icon;
        return (
          <div
            key={card.id}
            className="flex flex-col justify-between rounded-2xl border border-gray-100 bg-white p-6 shadow-sm transition hover:-translate-y-0.5 hover:border-emerald-200 hover:shadow-md"
          >
            <div>
              <span className="inline-flex h-12 w-12 items-center justify-center rounded-2xl bg-mint-bg text-primary">
                <Icon className="h-6 w-6" aria-hidden="true" />
              </span>
              <h2 className="mt-4 font-display text-xl font-bold text-dark">
                {card.title}
              </h2>
              <p className="mt-1.5 text-sm text-muted">{card.subtitle}</p>
              <ul className="mt-5 space-y-2 text-xs text-dark sm:text-sm">
                {card.benefits.map((benefit) => (
                  <li key={benefit} className="flex items-start gap-2">
                    <Check className="mt-0.5 h-4 w-4 shrink-0 text-secondary" aria-hidden="true" />
                    <span>{benefit}</span>
                  </li>
                ))}
              </ul>
            </div>

            <Link
              to={card.to}
              className="mt-6 inline-flex w-full items-center justify-center gap-2 rounded-xl bg-primary px-4 py-2.5 text-sm font-semibold text-white shadow-sm transition hover:bg-primary-dark focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
            >
              {card.buttonLabel}
              <ArrowRight className="h-4 w-4" aria-hidden="true" />
            </Link>
          </div>
        );
      })}
    </div>
  );
}
