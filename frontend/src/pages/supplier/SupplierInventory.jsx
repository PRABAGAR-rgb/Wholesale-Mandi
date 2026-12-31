import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { getNavConfigForRoles } from '../../components/dashboard/dashboardNavConfig';
import StockManagementView from '../../components/inventory/StockManagementView';
import { useAuth } from '../../hooks/useAuth';

export default function SupplierInventory() {
  const { roles, permissions } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles, permissions);

  return (
    <DashboardLayout
      title="Supplier Inventory & Batches"
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'Supplier' }, { label: 'Inventory' }]}
      navItems={navItems}
    >
      <StockManagementView scope="supplier" defaultTab="summary" />
    </DashboardLayout>
  );
}
