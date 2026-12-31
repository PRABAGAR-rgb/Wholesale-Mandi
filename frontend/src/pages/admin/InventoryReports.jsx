import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { getNavConfigForRoles } from '../../components/dashboard/dashboardNavConfig';
import InventoryDashboardView from '../../components/inventory/InventoryDashboardView';
import { useAuth } from '../../hooks/useAuth';

export default function InventoryReports() {
  const { roles, permissions } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles, permissions);

  return (
    <DashboardLayout
      title="Inventory Reports & CSV Exports"
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'Admin' }, { label: 'Inventory' }, { label: 'Reports' }]}
      navItems={navItems}
    >
      <InventoryDashboardView scope="admin" />
    </DashboardLayout>
  );
}
