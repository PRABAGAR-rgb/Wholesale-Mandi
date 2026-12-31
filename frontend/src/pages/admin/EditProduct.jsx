import { useParams } from 'react-router-dom';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { getNavConfigForRoles } from '../../components/dashboard/dashboardNavConfig';
import ProductFormWizard from '../../components/inventory/ProductFormWizard';
import { ROUTES } from '../../constants/routes';
import { useAuth } from '../../hooks/useAuth';

export default function EditProduct() {
  const { id } = useParams();
  const { roles, permissions } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles, permissions);

  return (
    <DashboardLayout
      title="Edit Wholesale Vegetable"
      roleLabel={roleLabel}
      breadcrumbs={[
        { label: 'Admin' },
        { label: 'Products', to: ROUTES.ADMIN_PRODUCTS },
        { label: `Edit #${id}` },
      ]}
      navItems={navItems}
    >
      <ProductFormWizard scope="admin" productId={id} backRoute={ROUTES.ADMIN_PRODUCTS} />
    </DashboardLayout>
  );
}
