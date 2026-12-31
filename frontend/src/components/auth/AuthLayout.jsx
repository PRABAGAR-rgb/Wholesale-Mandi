import { Link } from 'react-router-dom';
import { ArrowLeft, CheckCircle2, Leaf } from 'lucide-react';
import { BRAND } from '../../constants';
import { ROUTES } from '../../constants/routes';
import heroWholesaleImage from '../../assets/images/hero-wholesale.svg';
import fallbackProduceImage from '../../assets/images/vegetable-fallback.svg';

/**
 * Responsive split-screen layout for FreshBulk login and authentication pages.
 */
export default function AuthLayout({ children, showSplitHero = true }) {
  return (
    <div className="min-h-screen bg-mint-bg/40">
      <div
        className={`mx-auto grid min-h-screen max-w-7xl grid-cols-1 ${
          showSplitHero ? 'lg:grid-cols-12' : ''
        }`}
      >
        {showSplitHero && (
          <div className="hidden flex-col justify-between bg-gradient-to-br from-primary via-primary-dark to-emerald-900 p-10 text-white lg:col-span-5 lg:flex">
            <div>
              <Link to={ROUTES.HOME} className="inline-flex items-center gap-2.5">
                <span className="flex h-10 w-10 items-center justify-center rounded-xl bg-white/10">
                  <Leaf className="h-5 w-5 text-secondary" aria-hidden="true" />
                </span>
                <span className="font-display text-xl font-bold">{BRAND.name}</span>
              </Link>

              <h1 className="mt-10 font-display text-3xl font-extrabold leading-tight xl:text-4xl">
                {BRAND.tagline}
              </h1>
              <p className="mt-3 text-sm leading-relaxed text-emerald-100/90">
                {BRAND.secondaryTagline} Built for wholesalers, hotels,
                restaurants, supermarkets, farmers, and delivery partners.
              </p>

              <ul className="mt-6 space-y-2.5 text-sm text-emerald-50">
                <li className="flex items-center gap-2">
                  <CheckCircle2 className="h-4 w-4 text-secondary" aria-hidden="true" />
                  Role-based wholesale access &amp; secure sessions
                </li>
                <li className="flex items-center gap-2">
                  <CheckCircle2 className="h-4 w-4 text-secondary" aria-hidden="true" />
                  Verified supplier &amp; delivery partner onboarding
                </li>
                <li className="flex items-center gap-2">
                  <CheckCircle2 className="h-4 w-4 text-secondary" aria-hidden="true" />
                  Saved business &amp; warehouse delivery addresses
                </li>
              </ul>
            </div>

            <div className="mt-8 overflow-hidden rounded-2xl border border-white/15 bg-white/10 p-2">
              <img
                src={heroWholesaleImage}
                alt="Fresh wholesale vegetables"
                onError={(e) => {
                  e.currentTarget.src = fallbackProduceImage;
                }}
                className="h-52 w-full rounded-xl object-cover"
              />
            </div>
          </div>
        )}

        <div
          className={`flex flex-col justify-center px-4 py-10 sm:px-8 ${
            showSplitHero ? 'lg:col-span-7 lg:px-14' : 'mx-auto w-full max-w-3xl'
          }`}
        >
          <div className="mb-6 flex items-center justify-between lg:hidden">
            <Link to={ROUTES.HOME} className="inline-flex items-center gap-2">
              <span className="flex h-9 w-9 items-center justify-center rounded-xl bg-primary text-white">
                <Leaf className="h-5 w-5 text-secondary" aria-hidden="true" />
              </span>
              <span className="font-display text-lg font-bold text-primary">{BRAND.name}</span>
            </Link>
            <Link
              to={ROUTES.HOME}
              className="inline-flex items-center gap-1.5 text-xs font-semibold text-primary hover:underline"
            >
              <ArrowLeft className="h-3.5 w-3.5" aria-hidden="true" />
              Back to Home
            </Link>
          </div>
          {children}
        </div>
      </div>
    </div>
  );
}
