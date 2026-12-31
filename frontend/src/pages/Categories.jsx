import { FolderTree } from 'lucide-react';
import Breadcrumb from '../components/common/Breadcrumb';
import CategoryCard from '../components/categories/CategoryCard';
import LoadingSkeleton from '../components/common/LoadingSkeleton';
import ErrorState from '../components/common/ErrorState';
import EmptyState from '../components/common/EmptyState';
import { useCategories } from '../hooks/useCategories';

export default function Categories() {
  const { categories, loading, error, reload } = useCategories();

  return (
    <div className="mx-auto max-w-7xl px-4 py-8 sm:px-6 lg:px-8">
        <Breadcrumb items={[{ label: 'Categories' }]} />

        <div className="border-b border-gray-200 pb-6">
          <h1 className="font-display text-3xl font-bold text-dark">
            Wholesale Vegetable Categories
          </h1>
          <p className="mt-1 text-sm text-muted">
            Select a category to inspect available varieties, grades, and bulk tier quantities.
          </p>
        </div>

        <div className="mt-8">
          {loading ? (
            <LoadingSkeleton count={6} />
          ) : error ? (
            <ErrorState title="Could not load categories" message={error} onRetry={reload} />
          ) : categories.length === 0 ? (
            <EmptyState
              icon={FolderTree}
              title="No active categories available"
              description="Wholesale vegetable categories will appear once configured."
            />
          ) : (
            <div className="grid grid-cols-1 gap-6 sm:grid-cols-2 lg:grid-cols-3">
              {categories.map((category) => (
                <CategoryCard key={category.id || category.slug} category={category} />
              ))}
            </div>
          )}
        </div>
    </div>
  );
}
