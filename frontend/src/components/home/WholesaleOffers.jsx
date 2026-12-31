import { Link } from 'react-router-dom';
import { ArrowRight, Tag } from 'lucide-react';
import { ROUTES } from '../../constants/routes';
import { formatCurrency, formatQuantity, formatUnitLabel } from '../../utils/currencyFormatter';

export default function WholesaleOffers({ products = [] }) {
  const bulkProducts = (products || []).filter(
    (p) => p.bulkPricingAvailable && p.lowestBulkPrice && Number(p.lowestBulkPrice) < Number(p.basePrice)
  );

  if (bulkProducts.length === 0) {
    return null;
  }

  return (
    <section className="mx-auto max-w-7xl px-4 py-12 sm:px-6 lg:px-8" aria-labelledby="offers-heading">
      <div className="rounded-3xl border border-amber-200 bg-gradient-to-br from-amber-50/80 via-white to-mint-bg p-6 sm:p-8">
        <div className="flex flex-wrap items-end justify-between gap-4">
          <div>
            <span className="inline-flex items-center gap-1.5 rounded-full bg-amber-100 px-3 py-1 text-xs font-bold text-amber-900">
              <Tag className="h-3.5 w-3.5" aria-hidden="true" />
              Active Bulk Slab Tiers (Catalogue Demo Rates)
            </span>
            <h2 id="offers-heading" className="mt-2 font-display text-2xl font-bold text-dark">
              Wholesale Volume Tier Pricing
            </h2>
            <p className="mt-1 text-sm text-muted">
              Lower per-unit catalogue rates automatically apply in your estimate preview when buying larger bulk quantities.
            </p>
          </div>

          <Link
            to={ROUTES.PRODUCTS}
            className="inline-flex items-center gap-1.5 text-sm font-semibold text-primary hover:underline"
          >
            Compare all bulk tiers
            <ArrowRight className="h-4 w-4" aria-hidden="true" />
          </Link>
        </div>

        <div className="mt-6 grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
          {bulkProducts.slice(0, 4).map((prod) => (
            <Link
              key={prod.id}
              to={`${ROUTES.PRODUCTS}/${prod.slug}`}
              className="rounded-2xl border border-amber-200/70 bg-white p-4 shadow-xs transition hover:-translate-y-0.5 hover:shadow-md"
            >
              <p className="text-xs font-semibold text-primary">{prod.categoryName}</p>
              <h3 className="mt-1 font-display text-base font-bold text-dark">{prod.name}</h3>
              <div className="mt-3 flex items-baseline gap-2">
                <span className="font-display text-lg font-bold text-amber-700">
                  From {formatCurrency(prod.lowestBulkPrice)}/{formatUnitLabel(prod.baseUnit)}
                </span>
                <span className="text-xs text-muted line-through">
                  {formatCurrency(prod.basePrice)}
                </span>
              </div>
              <p className="mt-1 text-xs text-muted">
                Min. order: {formatQuantity(prod.minimumOrderQuantity, prod.baseUnit)}
              </p>
            </Link>
          ))}
        </div>
      </div>
    </section>
  );
}
