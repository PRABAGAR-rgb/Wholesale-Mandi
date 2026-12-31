import { Link } from 'react-router-dom';
import { Headphones, RefreshCw, Truck } from 'lucide-react';
import { ROUTES } from '../../constants/routes';

export default function AnnouncementBar() {
  return (
    <div className="bg-primary text-white">
      <div className="mx-auto flex max-w-7xl flex-wrap items-center justify-between gap-x-6 gap-y-1 px-4 py-2 text-xs sm:px-6 lg:px-8">
        <div className="flex flex-wrap items-center gap-x-5 gap-y-1">
          <span className="inline-flex items-center gap-1.5 font-medium">
            <Truck className="h-3.5 w-3.5 text-secondary" aria-hidden="true" />
            B2B Wholesale Vegetable Marketplace · Flexible Bulk Quantities
          </span>
          <span className="hidden items-center gap-1.5 text-emerald-100 md:inline-flex">
            <RefreshCw className="h-3.5 w-3.5 text-secondary" aria-hidden="true" />
            Catalogue rates updated regularly (Demo Seed Data)
          </span>
        </div>
        <Link
          to={ROUTES.CONTACT}
          className="inline-flex items-center gap-1.5 rounded font-medium text-emerald-100 underline-offset-4 transition hover:text-white hover:underline focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-white"
        >
          <Headphones className="h-3.5 w-3.5" aria-hidden="true" />
          Customer support
        </Link>
      </div>
    </div>
  );
}
