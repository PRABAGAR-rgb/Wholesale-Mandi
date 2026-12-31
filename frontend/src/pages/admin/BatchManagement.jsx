import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { getNavConfigForRoles } from '../../components/dashboard/dashboardNavConfig';
import StockManagementView from '../../components/inventory/StockManagementView';
import { useAuth } from '../../hooks/useAuth';

export default function BatchManagement() {
  const { roles, permissions } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles, permissions);

  return (
    <DashboardLayout
      title="FEFO Stock Batches"
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'Admin' }, { label: 'Inventory' }, { label: 'Stock Batches' }]}
      navItems={navItems}
    >
      <StockManagementView scope="admin" defaultTab="batches" />
    </DashboardLayout>
  );
}
