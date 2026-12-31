import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { getNavConfigForRoles } from '../../components/dashboard/dashboardNavConfig';
import InventoryDashboardView from '../../components/inventory/InventoryDashboardView';
import { useAuth } from '../../hooks/useAuth';

export default function SupplierReports() {
  const { roles, permissions } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles, permissions);

  return (
    <DashboardLayout
      title="Supplier Inventory Reports"
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'Supplier' }, { label: 'Inventory Reports' }]}
      navItems={navItems}
    >
      <InventoryDashboardView scope="supplier" />
    </DashboardLayout>
  );
}
