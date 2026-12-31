import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { Sparkles } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { getNavConfigForRoles } from '../../components/dashboard/dashboardNavConfig';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import { useAuth } from '../../hooks/useAuth';
import { analyticsService } from '../../services/analyticsService';
import { ROUTES } from '../../constants/routes';
import { formatCurrency } from '../../utils/currencyFormatter';

export default function RecommendedProducts() {
  const { roles, permissions } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles, permissions);

  const [items, setItems] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    analyticsService
      .getCustomerRecommendations(12)
      .then(setItems)
      .catch((err) => setError(err?.message || 'Unable to load product recommendations.'))
      .finally(() => setLoading(false));
  }, []);

  return (
    <DashboardLayout
      title="Personalized Wholesale Recommendations"
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'Customer' }, { label: 'Recommendations' }]}
      navItems={navItems}
    >
      {loading ? (
        <LoadingSpinner label="Finding best matching fresh vegetables..." />
      ) : error ? (
        <ErrorMessage message={error} />
      ) : (
        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-3">
          {items.map((p) => (
            <div key={p.productId} className="flex flex-col justify-between rounded-2xl border border-emerald-100 bg-white p-5 shadow-sm">
              <div>
                <div className="flex items-center justify-between gap-2">
                  <span className="rounded-full bg-emerald-50 px-2.5 py-0.5 text-xs font-semibold text-emerald-800">{p.categoryName}</span>
                  <span className="text-xs text-gray-500">{p.confidenceScore}% match</span>
                </div>
                <h3 className="mt-2 font-display text-base font-bold text-gray-900">{p.productName}</h3>
                <p className="mt-1 text-xs text-emerald-700 flex items-center gap-1">
                  <Sparkles className="h-3.5 w-3.5" /> {p.reason}
                </p>
              </div>
              <div className="mt-4 flex items-center justify-between border-t border-gray-100 pt-3">
                <div>
                  <p className="text-base font-bold text-emerald-800">{formatCurrency(p.currentPrice)} / {p.sellingUnit}</p>
                  <p className="text-xs text-gray-500">MOQ: {p.minimumOrderQuantity} · In Stock: {Number(p.availableStockKg).toFixed(0)} kg</p>
                </div>
                <Link to={ROUTES.PRODUCTS} className="rounded-lg bg-emerald-800 px-3 py-1.5 text-xs font-semibold text-white hover:bg-emerald-900">
                  Order
                </Link>
              </div>
            </div>
          ))}
        </div>
      )}
    </DashboardLayout>
  );
}
