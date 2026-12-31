import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { getNavConfigForRoles } from '../../components/dashboard/dashboardNavConfig';
import ProductManagementView from '../../components/inventory/ProductManagementView';
import { ROUTES } from '../../constants/routes';
import { useAuth } from '../../hooks/useAuth';

export default function ProductManagement() {
  const { roles, permissions } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles, permissions);

  return (
    <DashboardLayout
      title="Product Management"
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'Admin' }, { label: 'Products' }]}
      navItems={navItems}
    >
      <ProductManagementView
        scope="admin"
        addRoute={ROUTES.ADMIN_ADD_PRODUCT}
        editRouteBuilder={(id) => `/admin/products/${id}/edit`}
      />
    </DashboardLayout>
  );
}
