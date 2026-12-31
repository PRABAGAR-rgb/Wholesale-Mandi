import { ROUTES } from './routes';

export const ROLES = {
  SUPER_ADMIN: 'SUPER_ADMIN',
  ADMIN: 'ADMIN',
  CUSTOMER: 'CUSTOMER',
  SUPPLIER: 'SUPPLIER',
  DELIVERY_PARTNER: 'DELIVERY_PARTNER',
};

/**
 * Deterministic role precedence when multiple roles are assigned.
 */
export const ROLE_PRIORITY = [
  ROLES.SUPER_ADMIN,
  ROLES.ADMIN,
  ROLES.CUSTOMER,
  ROLES.SUPPLIER,
  ROLES.DELIVERY_PARTNER,
];

export const ROLE_DASHBOARDS = {
  [ROLES.SUPER_ADMIN]: {
    label: 'Super Admin Dashboard',
    path: ROUTES.SUPER_ADMIN_DASHBOARD,
  },
  [ROLES.ADMIN]: {
    label: 'Admin Dashboard',
    path: ROUTES.ADMIN_DASHBOARD,
  },
  [ROLES.CUSTOMER]: {
    label: 'Customer Dashboard',
    path: ROUTES.CUSTOMER_DASHBOARD,
  },
  [ROLES.SUPPLIER]: {
    label: 'Supplier Dashboard',
    path: ROUTES.SUPPLIER_DASHBOARD,
  },
  [ROLES.DELIVERY_PARTNER]: {
    label: 'Delivery Dashboard',
    path: ROUTES.DELIVERY_DASHBOARD,
  },
};

export function getDefaultDashboardForRoles(roles = []) {
  for (const role of ROLE_PRIORITY) {
    if (roles.includes(role)) {
      return ROLE_DASHBOARDS[role].path;
    }
  }
  return ROUTES.HOME;
}

export const BUSINESS_TYPE_OPTIONS = [
  { value: 'RETAILER', label: 'Retailer' },
  { value: 'HOTEL', label: 'Hotel' },
  { value: 'RESTAURANT', label: 'Restaurant' },
  { value: 'SUPERMARKET', label: 'Supermarket' },
  { value: 'VEGETABLE_VENDOR', label: 'Vegetable Vendor' },
  { value: 'CATERING', label: 'Catering Business' },
  { value: 'INDIVIDUAL', label: 'Individual' },
  { value: 'OTHER', label: 'Other' },
];

export const VEHICLE_TYPE_OPTIONS = [
  { value: 'BICYCLE', label: 'Bicycle' },
  { value: 'TWO_WHEELER', label: 'Two-wheeler' },
  { value: 'AUTO', label: 'Auto' },
  { value: 'MINI_TRUCK', label: 'Mini Truck' },
  { value: 'TRUCK', label: 'Truck' },
  { value: 'OTHER', label: 'Other' },
];

export const ADDRESS_TYPE_OPTIONS = [
  { value: 'BUSINESS', label: 'Business' },
  { value: 'WAREHOUSE', label: 'Warehouse' },
  { value: 'HOME', label: 'Home' },
  { value: 'OTHER', label: 'Other' },
];
