import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { getNavConfigForRoles } from '../../components/dashboard/dashboardNavConfig';
import ProductManagementView from '../../components/inventory/ProductManagementView';
import { useAuth } from '../../hooks/useAuth';

export default function ProductApprovals() {
  const { roles, permissions } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles, permissions);

  return (
    <DashboardLayout
      title="Product Approvals Queue"
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'Admin' }, { label: 'Product Approvals' }]}
      navItems={navItems}
    >
      <ProductManagementView
        scope="admin"
        fixedStatus="PENDING_APPROVAL"
        editRouteBuilder={(id) => `/admin/products/${id}/edit`}
      />
    </DashboardLayout>
  );
}
