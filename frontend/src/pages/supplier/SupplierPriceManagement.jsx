import { useState } from 'react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { getNavConfigForRoles } from '../../components/dashboard/dashboardNavConfig';
import BulkPricingManagerView from '../../components/inventory/BulkPricingManagerView';
import DailyPriceManagementView from '../../components/inventory/DailyPriceManagementView';
import { useAuth } from '../../hooks/useAuth';

export default function SupplierPriceManagement() {
  const { roles, permissions } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles, permissions);
  const [tab, setTab] = useState('daily');

  return (
    <DashboardLayout
      title="Supplier Wholesale Pricing"
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'Supplier' }, { label: 'Wholesale Pricing' }]}
      navItems={navItems}
    >
      <div className="space-y-5">
        <div className="flex gap-2">
          <button
            type="button"
            onClick={() => setTab('daily')}
            className={`rounded-xl px-4 py-2 text-xs font-semibold cursor-pointer ${
              tab === 'daily' ? 'bg-primary text-white' : 'bg-white text-dark border border-gray-200'
            }`}
          >
            Daily Base Prices
          </button>
          <button
            type="button"
            onClick={() => setTab('bulk')}
            className={`rounded-xl px-4 py-2 text-xs font-semibold cursor-pointer ${
              tab === 'bulk' ? 'bg-primary text-white' : 'bg-white text-dark border border-gray-200'
            }`}
          >
            Bulk Quantity Tiers
          </button>
        </div>

        {tab === 'daily' ? (
          <DailyPriceManagementView scope="supplier" />
        ) : (
          <BulkPricingManagerView scope="supplier" />
        )}
      </div>
    </DashboardLayout>
  );
}
