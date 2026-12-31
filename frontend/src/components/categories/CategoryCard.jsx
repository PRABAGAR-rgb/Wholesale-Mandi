import { Link } from 'react-router-dom';
import { ArrowRight, Package } from 'lucide-react';
import { ROUTES } from '../../constants/routes';
import { getCategoryImageSrc, handleImageError, FALLBACK_CATEGORY_IMAGE } from '../../utils/imageFallback';

export default function CategoryCard({ category }) {
  return (
    <Link
      to={`${ROUTES.CATEGORIES}/${category.slug}`}
      className="group flex flex-col overflow-hidden rounded-2xl border border-gray-200 bg-white shadow-sm transition hover:-translate-y-0.5 hover:border-emerald-300 hover:shadow-md focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
    >
      <div className="relative h-36 w-full overflow-hidden bg-mint-bg">
        <img
          src={getCategoryImageSrc(category.imageUrl)}
          alt={category.name}
          loading="lazy"
          onError={handleImageError(FALLBACK_CATEGORY_IMAGE)}
          className="h-full w-full object-cover transition duration-300 group-hover:scale-105"
        />
      </div>

      <div className="flex flex-1 flex-col justify-between p-4">
        <div>
          <h3 className="font-display text-base font-bold text-dark group-hover:text-primary">
            {category.name}
          </h3>
          {category.description && (
            <p className="mt-1 line-clamp-2 text-xs text-muted">{category.description}</p>
          )}
        </div>

        <div className="mt-3 flex items-center justify-between border-t border-gray-100 pt-3 text-xs font-semibold">
          <span className="inline-flex items-center gap-1 text-muted">
            <Package className="h-3.5 w-3.5 text-primary" aria-hidden="true" />
            {category.productCount ?? 0} {category.productCount === 1 ? 'vegetable' : 'vegetables'}
          </span>
          <span className="inline-flex items-center gap-1 text-primary group-hover:translate-x-0.5 transition">
            Browse
            <ArrowRight className="h-3.5 w-3.5" aria-hidden="true" />
          </span>
        </div>
      </div>
    </Link>
  );
}
