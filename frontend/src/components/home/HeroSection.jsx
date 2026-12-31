import { Link } from 'react-router-dom';
import { ArrowRight, LineChart, ShoppingBag, Sprout } from 'lucide-react';
import { BRAND } from '../../constants';
import { ROUTES } from '../../constants/routes';
import heroBannerImg from '../../assets/images/banners/hero-mandi-banner.svg';

export default function HeroSection() {
  return (
    <section className="relative overflow-hidden bg-gradient-to-br from-mint-bg via-white to-emerald-50/70">
      <div className="mx-auto grid max-w-7xl grid-cols-1 items-center gap-10 px-4 py-12 sm:px-6 sm:py-16 lg:grid-cols-12 lg:px-8">
        <div className="lg:col-span-7">
          <span className="inline-flex items-center gap-2 rounded-full border border-emerald-200 bg-white px-3.5 py-1.5 text-xs font-semibold text-primary shadow-xs">
            <Sprout className="h-4 w-4 text-secondary" aria-hidden="true" />
            B2B Wholesale Vegetable Marketplace
          </span>

          <h1 className="mt-5 font-display text-4xl font-extrabold tracking-tight text-dark sm:text-5xl">
            {BRAND.tagline}
          </h1>

          <p className="mt-4 max-w-2xl text-base leading-relaxed text-muted sm:text-lg">
            Discover fresh vegetables, flexible bulk quantities and wholesale purchasing options for
            your business — built for retailers, hotels, restaurants, supermarkets, vendors, and
            catering kitchens.
          </p>

          <div className="mt-8 flex flex-wrap items-center gap-4">
            <Link
              to={ROUTES.PRODUCTS}
              className="inline-flex items-center gap-2 rounded-xl bg-primary px-6 py-3.5 text-sm font-semibold text-white shadow-sm transition hover:bg-primary-dark focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary focus-visible:ring-offset-2"
            >
              <ShoppingBag className="h-4 w-4" aria-hidden="true" />
              Shop Vegetables
              <ArrowRight className="h-4 w-4" aria-hidden="true" />
            </Link>

            <Link
              to={ROUTES.MARKET_PRICES}
              className="inline-flex items-center gap-2 rounded-xl border border-emerald-200 bg-white px-6 py-3.5 text-sm font-semibold text-primary shadow-xs transition hover:bg-mint-bg focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
            >
              <LineChart className="h-4 w-4" aria-hidden="true" />
              View Market Prices
            </Link>
          </div>
        </div>

        <div className="lg:col-span-5">
          <div className="overflow-hidden rounded-3xl border border-emerald-100 bg-white p-4 shadow-md">
            <img
              src={heroBannerImg}
              alt="FreshBulk wholesale vegetables"
              className="h-64 w-full rounded-2xl object-cover sm:h-72"
            />
            <div className="mt-4 grid grid-cols-3 gap-3 text-center">
              <div className="rounded-xl bg-mint-bg p-3">
                <p className="font-display text-sm font-bold text-primary">Bulk Slabs</p>
                <p className="mt-0.5 text-[11px] text-muted">Tiered unit rates</p>
              </div>
              <div className="rounded-xl bg-mint-bg p-3">
                <p className="font-display text-sm font-bold text-primary">Graded Lots</p>
                <p className="mt-0.5 text-[11px] text-muted">Grade A / B / C</p>
              </div>
              <div className="rounded-xl bg-mint-bg p-3">
                <p className="font-display text-sm font-bold text-primary">B2B Units</p>
                <p className="mt-0.5 text-[11px] text-muted">Kg, bag, crate</p>
              </div>
            </div>
          </div>
        </div>
      </div>
    </section>
  );
}
