import { Layers, Leaf, ShieldCheck } from 'lucide-react';
import Button from '../components/common/Button';
import { BRAND, ROUTES } from '../constants';

export default function About() {
  return (
    <div className="mx-auto max-w-5xl px-4 py-12 sm:px-6 lg:px-8">
      <span className="text-xs font-semibold uppercase tracking-wider text-primary">
        About {BRAND.name}
      </span>
      <h1 className="mt-1 font-display text-3xl font-bold text-dark sm:text-4xl">
        Bulk buying made simple for your business.
      </h1>
      <p className="mt-4 text-base leading-relaxed text-muted">
        {BRAND.fullTitle} is being engineered as a reliable B2B produce
        marketplace connecting wholesale vegetable suppliers with hotels,
        restaurants, supermarkets, retail stores, catering companies, and local
        vegetable vendors.
      </p>

      <div className="mt-10 grid grid-cols-1 gap-6 md:grid-cols-3">
        <div className="rounded-2xl border border-gray-100 bg-mint-bg/50 p-6">
          <Leaf className="h-6 w-6 text-primary" aria-hidden="true" />
          <h2 className="mt-3 font-display text-lg font-bold text-dark">
            Wholesale Focus
          </h2>
          <p className="mt-2 text-sm text-muted">
            Structured around kilogram minimum orders, bulk crates, and
            consistent quality grades for commercial buyers.
          </p>
        </div>
        <div className="rounded-2xl border border-gray-100 bg-mint-bg/50 p-6">
          <Layers className="h-6 w-6 text-primary" aria-hidden="true" />
          <h2 className="mt-3 font-display text-lg font-bold text-dark">
            Phase 1 Foundation
          </h2>
          <p className="mt-2 text-sm text-muted">
            Currently establishing the Spring Boot, MySQL/Flyway, and React +
            Tailwind CSS v4 technical foundation before business module rollout.
          </p>
        </div>
        <div className="rounded-2xl border border-gray-100 bg-mint-bg/50 p-6">
          <ShieldCheck className="h-6 w-6 text-primary" aria-hidden="true" />
          <h2 className="mt-3 font-display text-lg font-bold text-dark">
            Security-First Roadmap
          </h2>
          <p className="mt-2 text-sm text-muted">
            Stateless security, environment-driven secrets, and upcoming JWT
            role-based access control for buyers, suppliers, and admins.
          </p>
        </div>
      </div>

      {/* Placeholder Legal & Policy Sections */}
      <div className="mt-12 space-y-6 rounded-2xl border border-gray-100 bg-white p-6 shadow-sm">
        <div>
          <h2 className="font-display text-lg font-bold text-dark">
            Privacy Policy &amp; Terms (Phase 1 Placeholder)
          </h2>
          <p className="mt-2 text-sm text-muted">
            Formal privacy, data retention, and wholesale terms of service
            documentation will be published prior to user registration and live
            order processing in subsequent phases.
          </p>
        </div>
        <div className="flex flex-wrap gap-3">
          <Button to={ROUTES.PRODUCTS} variant="primary" size="sm">
            Browse Demo Catalog
          </Button>
          <Button to={ROUTES.CONTACT} variant="outline" size="sm">
            Contact Placeholder
          </Button>
        </div>
      </div>
    </div>
  );
}
