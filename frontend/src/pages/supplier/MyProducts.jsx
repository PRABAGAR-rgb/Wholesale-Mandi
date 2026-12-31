import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { getNavConfigForRoles } from '../../components/dashboard/dashboardNavConfig';
import ProductManagementView from '../../components/inventory/ProductManagementView';
import { ROUTES } from '../../constants/routes';
import { useAuth } from '../../hooks/useAuth';

export default function MyProducts() {
  const { roles, permissions } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles, permissions);

  return (
    <DashboardLayout
      title="My Vegetable Listings"
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'Supplier' }, { label: 'My Products' }]}
      navItems={navItems}
    >
      <ProductManagementView
        scope="supplier"
        addRoute={ROUTES.SUPPLIER_ADD_PRODUCT}
        editRouteBuilder={(id) => `/supplier/products/${id}/edit`}
      />
    </DashboardLayout>
  );
}
