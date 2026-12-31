import { useParams } from 'react-router-dom';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { getNavConfigForRoles } from '../../components/dashboard/dashboardNavConfig';
import ProductFormWizard from '../../components/inventory/ProductFormWizard';
import { ROUTES } from '../../constants/routes';
import { useAuth } from '../../hooks/useAuth';

export default function EditSupplierProduct() {
  const { id } = useParams();
  const { roles, permissions } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles, permissions);

  return (
    <DashboardLayout
      title="Edit Vegetable Listing"
      roleLabel={roleLabel}
      breadcrumbs={[
        { label: 'Supplier' },
        { label: 'My Products', to: ROUTES.SUPPLIER_PRODUCTS },
        { label: `Edit #${id}` },
      ]}
      navItems={navItems}
    >
      <ProductFormWizard scope="supplier" productId={id} backRoute={ROUTES.SUPPLIER_PRODUCTS} />
    </DashboardLayout>
  );
}
