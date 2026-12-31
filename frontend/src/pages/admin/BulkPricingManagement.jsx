import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { getNavConfigForRoles } from '../../components/dashboard/dashboardNavConfig';
import BulkPricingManagerView from '../../components/inventory/BulkPricingManagerView';
import { useAuth } from '../../hooks/useAuth';

export default function BulkPricingManagement() {
  const { roles, permissions } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles, permissions);

  return (
    <DashboardLayout
      title="Wholesale Bulk Pricing Tiers"
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'Admin' }, { label: 'Bulk Pricing' }]}
      navItems={navItems}
    >
      <BulkPricingManagerView scope="admin" />
    </DashboardLayout>
  );
}
