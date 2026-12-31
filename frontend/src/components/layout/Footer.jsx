import { Link } from 'react-router-dom';
import { Leaf, Mail, MapPin, Phone } from 'lucide-react';
import { BRAND, NAV_LINKS, VEGETABLE_CATEGORIES } from '../../constants';
import { ROUTES } from '../../constants/routes';

/**
 * Global FreshBulk footer with placeholder business contact details and Phase 4 information routes.
 */
export default function Footer() {
  const currentYear = new Date().getFullYear();

  return (
    <footer className="border-t border-emerald-100 bg-primary-dark text-emerald-50 pb-16 md:pb-0">
      <div className="mx-auto max-w-7xl px-4 py-12 sm:px-6 lg:px-8">
        <div className="grid grid-cols-1 gap-10 sm:grid-cols-2 lg:grid-cols-4">
          {/* Brand Column */}
          <div>
            <Link to={ROUTES.HOME} className="inline-flex items-center gap-2.5">
              <span className="flex h-9 w-9 items-center justify-center rounded-xl bg-white/10 text-secondary">
                <Leaf className="h-5 w-5" aria-hidden="true" />
              </span>
              <span className="font-display text-xl font-bold text-white">{BRAND.name}</span>
            </Link>
            <p className="mt-3 text-sm leading-relaxed text-emerald-100/90">
              {BRAND.tagline} Bulk wholesale vegetable buying for retailers, restaurants, hotels, and catering businesses.
            </p>
            <p className="mt-3 inline-block rounded-lg bg-white/10 px-3 py-1.5 text-xs text-emerald-100">
              Phase 4 Customer Marketplace
            </p>
          </div>

          {/* Quick Links */}
          <div>
            <h3 className="font-display text-sm font-semibold uppercase tracking-wider text-white">
              Quick Links
            </h3>
            <ul className="mt-4 space-y-2.5 text-sm">
              {NAV_LINKS.map((link) => (
                <li key={link.to}>
                  <Link
                    to={link.to}
                    className="text-emerald-100/85 transition hover:text-white hover:underline underline-offset-4"
                  >
                    {link.label}
                  </Link>
                </li>
              ))}
              <li>
                <Link
                  to={ROUTES.FAQ}
                  className="text-emerald-100/85 transition hover:text-white hover:underline underline-offset-4"
                >
                  Wholesale FAQ
                </Link>
              </li>
              <li>
                <Link
                  to={ROUTES.REGISTER}
                  className="text-emerald-100/85 transition hover:text-white hover:underline underline-offset-4"
                >
                  Wholesale Registration
                </Link>
              </li>
            </ul>
          </div>

          {/* Product Categories */}
          <div>
            <h3 className="font-display text-sm font-semibold uppercase tracking-wider text-white">
              Vegetable Categories
            </h3>
            <ul className="mt-4 space-y-2.5 text-sm">
              {VEGETABLE_CATEGORIES.map((category) => (
                <li key={category.id}>
                  <Link
                    to={`${ROUTES.CATEGORIES}/${category.id}`}
                    className="text-emerald-100/85 transition hover:text-white hover:underline underline-offset-4"
                  >
                    {category.name}
                  </Link>
                </li>
              ))}
            </ul>
          </div>

          {/* Customer Support & Contact Placeholders */}
          <div>
            <h3 className="font-display text-sm font-semibold uppercase tracking-wider text-white">
              Customer Support
            </h3>
            <ul className="mt-4 space-y-3 text-sm text-emerald-100/85">
              <li className="flex items-start gap-2.5">
                <MapPin className="mt-0.5 h-4 w-4 shrink-0 text-secondary" aria-hidden="true" />
                <span>Wholesale Mandi Hub Address (Placeholder — configure before launch)</span>
              </li>
              <li className="flex items-center gap-2.5">
                <Phone className="h-4 w-4 shrink-0 text-secondary" aria-hidden="true" />
                <span>+91 (000) 000-0000 (Placeholder)</span>
              </li>
              <li className="flex items-center gap-2.5">
                <Mail className="h-4 w-4 shrink-0 text-secondary" aria-hidden="true" />
                <span>support@freshbulk.example (Placeholder)</span>
              </li>
            </ul>
            <div className="mt-5 flex flex-wrap gap-3 text-xs text-emerald-200">
              <Link to={ROUTES.PRIVACY_POLICY} className="hover:text-white hover:underline">
                Privacy Policy
              </Link>
              <Link to={ROUTES.TERMS} className="hover:text-white hover:underline">
                Terms &amp; Conditions
              </Link>
              <Link to={ROUTES.SHIPPING_POLICY} className="hover:text-white hover:underline">
                Shipping Policy
              </Link>
              <Link to={ROUTES.REFUND_POLICY} className="hover:text-white hover:underline">
                Refund Policy
              </Link>
              <Link to={ROUTES.WHOLESALE_POLICY} className="hover:text-white hover:underline">
                Wholesale Policy
              </Link>
            </div>
          </div>
        </div>

        <div className="mt-10 border-t border-white/10 pt-6 text-center text-xs text-emerald-200/90 sm:flex sm:items-center sm:justify-between sm:text-left">
          <p>&copy; {currentYear} {BRAND.name} Marketplace. All rights reserved.</p>
          <p className="mt-2 sm:mt-0">
            Arun Wholesale Mandi · Fresh Vegetables. Better Prices.
          </p>
        </div>
      </div>
    </footer>
  );
}
