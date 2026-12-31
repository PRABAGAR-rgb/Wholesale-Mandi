import { MapPin, Package, ShieldCheck, Store } from 'lucide-react';
import { formatQuantity, formatUnitLabel } from '../../utils/currencyFormatter';

export default function ProductInformation({ product }) {
  if (!product) return null;

  const specs = [
    { label: 'SKU', value: product.sku },
    { label: 'Category', value: product.categoryName },
    { label: 'Quality Grade', value: String(product.qualityGrade || '').replace('_', ' ') },
    { label: 'Base Selling Unit', value: formatUnitLabel(product.baseUnit).toUpperCase() },
    { label: 'Minimum Order Qty', value: formatQuantity(product.minimumOrderQuantity, product.baseUnit) },
    { label: 'Order Increment', value: formatQuantity(product.quantityIncrement, product.baseUnit) },
    {
      label: 'Available Wholesale Stock',
      value: product.inStock ? formatQuantity(product.availableStock, product.baseUnit) : 'Out of stock',
    },
    { label: 'Origin Location', value: product.originLocation || 'Sourced via regional mandi network' },
    { label: 'Organic Classification', value: product.organic ? 'Organic Produce' : 'Conventional Wholesale' },
  ];

  return (
    <div className="grid grid-cols-1 gap-6 lg:grid-cols-3">
      {/* Specifications Table */}
      <div className="rounded-2xl border border-gray-200 bg-white p-6 shadow-xs lg:col-span-2">
        <h2 className="inline-flex items-center gap-2 font-display text-lg font-bold text-dark">
          <Package className="h-5 w-5 text-primary" aria-hidden="true" />
          Wholesale Specifications &amp; Description
        </h2>

        {product.description && (
          <p className="mt-3 text-sm leading-relaxed text-gray-700">{product.description}</p>
        )}

        <dl className="mt-5 grid grid-cols-1 gap-3 sm:grid-cols-2">
          {specs.map((spec) => (
            <div key={spec.label} className="rounded-xl border border-gray-100 bg-surface px-4 py-3">
              <dt className="text-xs font-medium text-muted">{spec.label}</dt>
              <dd className="mt-0.5 text-sm font-semibold text-dark">{spec.value}</dd>
            </div>
          ))}
        </dl>
      </div>

      {/* Supplier Card */}
      <div className="rounded-2xl border border-gray-200 bg-white p-6 shadow-xs">
        <h2 className="inline-flex items-center gap-2 font-display text-lg font-bold text-dark">
          <Store className="h-5 w-5 text-primary" aria-hidden="true" />
          Supplier Information
        </h2>

        <div className="mt-4 space-y-3 text-sm">
          <div>
            <p className="text-xs text-muted">Wholesale Supplier</p>
            <p className="font-semibold text-dark">{product.supplierName}</p>
          </div>
          {product.farmName && (
            <div>
              <p className="text-xs text-muted">Farm / Mandi Source</p>
              <p className="font-semibold text-dark">{product.farmName}</p>
            </div>
          )}
          {product.originLocation && (
            <div className="flex items-start gap-2 text-xs text-muted">
              <MapPin className="mt-0.5 h-4 w-4 shrink-0 text-primary" aria-hidden="true" />
              <span>Origin: {product.originLocation}</span>
            </div>
          )}
          <div className="rounded-xl bg-mint-bg p-3 text-xs text-primary-dark">
            <span className="inline-flex items-center gap-1.5 font-semibold">
              <ShieldCheck className="h-4 w-4 text-primary" aria-hidden="true" />
              Approved FreshBulk Supplier
            </span>
            <p className="mt-1 text-gray-700">
              Only active listings from verified suppliers are displayed in the public wholesale catalogue.
            </p>
          </div>
        </div>
      </div>
    </div>
  );
}
