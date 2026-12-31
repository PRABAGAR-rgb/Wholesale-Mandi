import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { getNavConfigForRoles } from '../../components/dashboard/dashboardNavConfig';
import StockManagementView from '../../components/inventory/StockManagementView';
import { useAuth } from '../../hooks/useAuth';

export default function StockManagement() {
  const { roles, permissions } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles, permissions);

  return (
    <DashboardLayout
      title="Stock Management"
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'Admin' }, { label: 'Inventory' }, { label: 'Stock Management' }]}
      navItems={navItems}
    >
      <StockManagementView scope="admin" defaultTab="summary" />
    </DashboardLayout>
  );
}
