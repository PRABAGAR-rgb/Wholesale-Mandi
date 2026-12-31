import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { getNavConfigForRoles } from '../../components/dashboard/dashboardNavConfig';
import ProductFormWizard from '../../components/inventory/ProductFormWizard';
import { ROUTES } from '../../constants/routes';
import { useAuth } from '../../hooks/useAuth';

export default function AddSupplierProduct() {
  const { roles, permissions } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles, permissions);

  return (
    <DashboardLayout
      title="Add New Vegetable Listing"
      roleLabel={roleLabel}
      breadcrumbs={[
        { label: 'Supplier' },
        { label: 'My Products', to: ROUTES.SUPPLIER_PRODUCTS },
        { label: 'Add Product' },
      ]}
      navItems={navItems}
    >
      <ProductFormWizard scope="supplier" backRoute={ROUTES.SUPPLIER_PRODUCTS} />
    </DashboardLayout>
  );
}
