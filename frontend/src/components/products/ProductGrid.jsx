import ProductCard from './ProductCard';

export default function ProductGrid({ products = [], onFeedback }) {
  return (
    <div className="grid grid-cols-2 gap-4 sm:gap-6 lg:grid-cols-3 xl:grid-cols-4">
      {products.map((product) => (
        <ProductCard key={product.id || product.slug} product={product} onFeedback={onFeedback} />
      ))}
    </div>
  );
}
