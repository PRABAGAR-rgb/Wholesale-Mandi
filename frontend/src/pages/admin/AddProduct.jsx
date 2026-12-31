import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { getNavConfigForRoles } from '../../components/dashboard/dashboardNavConfig';
import ProductFormWizard from '../../components/inventory/ProductFormWizard';
import { ROUTES } from '../../constants/routes';
import { useAuth } from '../../hooks/useAuth';

export default function AddProduct() {
  const { roles, permissions } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles, permissions);

  return (
    <DashboardLayout
      title="Add Wholesale Vegetable"
      roleLabel={roleLabel}
      breadcrumbs={[
        { label: 'Admin' },
        { label: 'Products', to: ROUTES.ADMIN_PRODUCTS },
        { label: 'Add Product' },
      ]}
      navItems={navItems}
    >
      <ProductFormWizard scope="admin" backRoute={ROUTES.ADMIN_PRODUCTS} />
    </DashboardLayout>
  );
}
