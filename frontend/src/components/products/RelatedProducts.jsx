import ProductGrid from './ProductGrid';

export default function RelatedProducts({ products = [], onFeedback }) {
  if (!products || products.length === 0) return null;

  return (
    <section className="mt-12 border-t border-gray-200 pt-10" aria-labelledby="related-heading">
      <div className="mb-6">
        <h2 id="related-heading" className="font-display text-2xl font-bold text-dark">
          Related Wholesale Vegetables
        </h2>
        <p className="mt-1 text-sm text-muted">
          Other active listings in the same category.
        </p>
      </div>
      <ProductGrid products={products} onFeedback={onFeedback} />
    </section>
  );
}
