import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { getNavConfigForRoles } from '../../components/dashboard/dashboardNavConfig';
import DailyPriceManagementView from '../../components/inventory/DailyPriceManagementView';
import { useAuth } from '../../hooks/useAuth';

export default function DailyPriceManagement() {
  const { roles, permissions } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles, permissions);

  return (
    <DashboardLayout
      title="Daily Wholesale Price Management"
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'Admin' }, { label: 'Daily Prices' }]}
      navItems={navItems}
    >
      <DailyPriceManagementView scope="admin" />
    </DashboardLayout>
  );
}
