import {
  AlertTriangle,
  ArrowLeftRight,
  Award,
  BarChart3,
  Bell,
  Bot,
  Boxes,
  CheckSquare,
  ClipboardList,
  CreditCard,
  FileSpreadsheet,
  FileText,
  FolderTree,
  Heart,
  History,
  IndianRupee,
  Layers,
  LayoutDashboard,
  Mail,
  MapPin,
  Package,
  PackageCheck,
  PlusCircle,
  Receipt,
  RotateCcw,
  ScrollText,
  Settings,
  Shield,
  ShieldCheck,
  ShoppingBag,
  ShoppingCart,
  Store,
  Tag,
  Trash2,
  TrendingUp,
  Truck,
  User,
  UserCheck,
  Users,
  Wallet,
} from 'lucide-react';
import { ROUTES } from '../../constants/routes';
import { ROLES, ROLE_PRIORITY } from '../../constants/roles';
import { PERMISSIONS } from '../../constants/permissions';

export const CUSTOMER_NAV = [
  { label: 'Dashboard', to: ROUTES.CUSTOMER_DASHBOARD, icon: LayoutDashboard, end: true },
  { label: 'Shop Vegetables', to: ROUTES.PRODUCTS, icon: ShoppingBag, permission: PERMISSIONS.VIEW_CATALOGUE },
  { label: 'Wishlist', to: ROUTES.WISHLIST, icon: Heart, permission: PERMISSIONS.MANAGE_OWN_WISHLIST },
  { label: 'Shopping Cart', to: ROUTES.CART, icon: ShoppingCart, permission: PERMISSIONS.MANAGE_OWN_CART },
  { label: 'My Orders', to: ROUTES.CUSTOMER_ORDERS, icon: ClipboardList, permission: PERMISSIONS.VIEW_OWN_ORDERS },
  { label: 'My Invoices', to: ROUTES.CUSTOMER_INVOICES, icon: FileText, permission: PERMISSIONS.VIEW_OWN_ORDERS },
  { label: 'My Refunds', to: ROUTES.CUSTOMER_REFUNDS, icon: RotateCcw, permission: PERMISSIONS.MANAGE_RETURNS },
  { label: 'Request Quotation', to: ROUTES.CUSTOMER_REQUEST_QUOTATION, icon: PlusCircle, permission: PERMISSIONS.REQUEST_QUOTATION },
  { label: 'My Quotations', to: ROUTES.CUSTOMER_QUOTATIONS, icon: FileText, permission: PERMISSIONS.REQUEST_QUOTATION },
  { label: 'My Credit Account', to: ROUTES.CUSTOMER_CREDIT, icon: CreditCard, permission: PERMISSIONS.VIEW_CUSTOMER_LEDGER },
  { label: 'Payment History', to: ROUTES.CUSTOMER_PAYMENTS, icon: Wallet, permission: PERMISSIONS.VIEW_CUSTOMER_LEDGER },
  { label: 'My Returns', to: ROUTES.CUSTOMER_RETURNS, icon: RotateCcw, permission: PERMISSIONS.MANAGE_RETURNS },
  { label: 'Purchase Analytics', to: ROUTES.CUSTOMER_PURCHASE_ANALYTICS, icon: BarChart3, permission: PERMISSIONS.VIEW_OWN_ANALYTICS },
  { label: 'Recommended for You', to: ROUTES.CUSTOMER_RECOMMENDATIONS, icon: TrendingUp, permission: PERMISSIONS.VIEW_OWN_ANALYTICS },
  { label: 'Saved Addresses', to: ROUTES.PROFILE_ADDRESSES, icon: MapPin, permission: PERMISSIONS.MANAGE_OWN_PROFILE },
  { label: 'My Profile', to: ROUTES.PROFILE, icon: User, end: true, permission: PERMISSIONS.MANAGE_OWN_PROFILE },
  { label: 'Account Security', to: ROUTES.PROFILE_SECURITY, icon: Shield, permission: PERMISSIONS.MANAGE_OWN_PROFILE },
  { label: 'Email Preferences', to: ROUTES.ACCOUNT_NOTIFICATIONS, icon: Bell, permission: PERMISSIONS.MANAGE_OWN_PROFILE },
  { label: 'Privacy & Data', to: ROUTES.ACCOUNT_PRIVACY, icon: ShieldCheck, permission: PERMISSIONS.MANAGE_OWN_PROFILE },
];

export const SUPPLIER_NAV = [
  { label: 'Dashboard', to: ROUTES.SUPPLIER_DASHBOARD, icon: LayoutDashboard, end: true },
  { label: 'My Products', to: ROUTES.SUPPLIER_PRODUCTS, icon: Package, permission: PERMISSIONS.MANAGE_OWN_PRODUCTS },
  { label: 'Add Product', to: ROUTES.SUPPLIER_ADD_PRODUCT, icon: PlusCircle, permission: PERMISSIONS.MANAGE_OWN_PRODUCTS },
  { label: 'My Inventory', to: ROUTES.SUPPLIER_INVENTORY, icon: Boxes, permission: PERMISSIONS.MANAGE_OWN_INVENTORY },
  { label: 'Wholesale Pricing', to: ROUTES.SUPPLIER_PRICES, icon: Tag, permission: PERMISSIONS.UPDATE_OWN_PRICES },
  { label: 'Assigned Orders', to: ROUTES.SUPPLIER_ORDERS, icon: ClipboardList, permission: PERMISSIONS.MANAGE_OWN_SUPPLIER_ORDERS },
  { label: 'Purchase Orders', to: ROUTES.SUPPLIER_PURCHASES, icon: FileSpreadsheet, permission: PERMISSIONS.MANAGE_OWN_SUPPLIER_ORDERS },
  { label: 'Goods Receipts', to: ROUTES.SUPPLIER_GOODS_RECEIPTS, icon: PackageCheck, permission: PERMISSIONS.MANAGE_OWN_SUPPLIER_ORDERS },
  { label: 'Payment History', to: ROUTES.SUPPLIER_PAYMENTS, icon: Wallet, permission: PERMISSIONS.VIEW_SUPPLIER_LEDGER },
  { label: 'My Ledger', to: ROUTES.SUPPLIER_LEDGER, icon: Receipt, permission: PERMISSIONS.VIEW_SUPPLIER_LEDGER },
  { label: 'Performance', to: ROUTES.SUPPLIER_PERFORMANCE, icon: Award, permission: PERMISSIONS.MANAGE_OWN_SUPPLIER_ORDERS },
  { label: 'Inventory Reports', to: ROUTES.SUPPLIER_REPORTS, icon: BarChart3, permission: PERMISSIONS.VIEW_OWN_INVENTORY_REPORTS },
  { label: 'Business Profile', to: ROUTES.PROFILE_EDIT, icon: Store, permission: PERMISSIONS.MANAGE_OWN_PROFILE },
  { label: 'Account Security', to: ROUTES.PROFILE_SECURITY, icon: Shield, permission: PERMISSIONS.MANAGE_OWN_PROFILE },
  { label: 'Email Preferences', to: ROUTES.ACCOUNT_NOTIFICATIONS, icon: Bell, permission: PERMISSIONS.MANAGE_OWN_PROFILE },
  { label: 'Privacy & Data', to: ROUTES.ACCOUNT_PRIVACY, icon: ShieldCheck, permission: PERMISSIONS.MANAGE_OWN_PROFILE },
];

export const DELIVERY_NAV = [
  { label: 'Dashboard', to: ROUTES.DELIVERY_DASHBOARD, icon: LayoutDashboard, end: true },
  { label: 'My Assignments', to: ROUTES.DELIVERY_ASSIGNMENTS, icon: Truck, permission: PERMISSIONS.UPDATE_ASSIGNED_DELIVERY },
  { label: 'Delivery History', to: ROUTES.DELIVERY_HISTORY, icon: History, permission: PERMISSIONS.UPDATE_ASSIGNED_DELIVERY },
  { label: 'COD Collections', to: ROUTES.DELIVERY_COD_COLLECTIONS, icon: IndianRupee, permission: PERMISSIONS.RECORD_COD_COLLECTION },
  { label: 'Delivery Reports', to: ROUTES.DELIVERY_REPORTS, icon: FileSpreadsheet, permission: PERMISSIONS.UPDATE_ASSIGNED_DELIVERY },
  { label: 'My Performance', to: ROUTES.DELIVERY_PERFORMANCE, icon: Award, permission: PERMISSIONS.VIEW_OWN_ANALYTICS },
  { label: 'My Profile', to: ROUTES.PROFILE, icon: User, end: true, permission: PERMISSIONS.MANAGE_OWN_PROFILE },
  { label: 'Account Security', to: ROUTES.PROFILE_SECURITY, icon: Shield, permission: PERMISSIONS.MANAGE_OWN_PROFILE },
  { label: 'Email Preferences', to: ROUTES.ACCOUNT_NOTIFICATIONS, icon: Bell, permission: PERMISSIONS.MANAGE_OWN_PROFILE },
  { label: 'Privacy & Data', to: ROUTES.ACCOUNT_PRIVACY, icon: ShieldCheck, permission: PERMISSIONS.MANAGE_OWN_PROFILE },
];

const ERP_ADMIN_MODULES = [
  { label: 'Business Overview', to: ROUTES.ADMIN_BUSINESS_DASHBOARD, icon: TrendingUp, permission: PERMISSIONS.VIEW_FINANCIAL_REPORTS, group: 'Dashboard' },
  { label: 'All Orders', to: ROUTES.ADMIN_ORDERS, icon: ClipboardList, permission: PERMISSIONS.MANAGE_ORDERS, group: 'Sales' },
  { label: 'Quotations', to: ROUTES.ADMIN_QUOTATIONS, icon: FileText, permission: PERMISSIONS.MANAGE_QUOTATIONS, group: 'Sales' },
  { label: 'Customer Returns', to: ROUTES.ADMIN_RETURNS, icon: RotateCcw, permission: PERMISSIONS.MANAGE_RETURNS, group: 'Sales' },
  { label: 'Delivery Zones', to: ROUTES.ADMIN_DELIVERY_ZONES, icon: MapPin, permission: PERMISSIONS.MANAGE_DELIVERY_ZONES, group: 'Sales' },
  { label: 'Purchase Orders', to: ROUTES.ADMIN_PURCHASES, icon: FileSpreadsheet, permission: PERMISSIONS.MANAGE_PURCHASES, group: 'Purchases' },
  { label: 'Create Purchase', to: ROUTES.ADMIN_CREATE_PURCHASE, icon: PlusCircle, permission: PERMISSIONS.MANAGE_PURCHASES, group: 'Purchases' },
  { label: 'Goods Receipts (GRN)', to: ROUTES.ADMIN_GOODS_RECEIPTS, icon: PackageCheck, permission: PERMISSIONS.RECEIVE_GOODS, group: 'Purchases' },
  { label: 'Purchase Returns', to: ROUTES.ADMIN_PURCHASE_RETURNS, icon: RotateCcw, permission: PERMISSIONS.MANAGE_RETURNS, group: 'Purchases' },
  { label: 'Products', to: ROUTES.ADMIN_PRODUCTS, icon: Package, permission: PERMISSIONS.MANAGE_PRODUCTS, group: 'Inventory' },
  { label: 'Categories', to: ROUTES.ADMIN_CATEGORIES, icon: FolderTree, permission: PERMISSIONS.MANAGE_CATEGORIES, group: 'Inventory' },
  { label: 'Product Approvals', to: ROUTES.ADMIN_PRODUCT_APPROVALS, icon: CheckSquare, permission: PERMISSIONS.APPROVE_PRODUCTS, group: 'Inventory' },
  { label: 'Daily Prices', to: ROUTES.ADMIN_DAILY_PRICES, icon: IndianRupee, permission: PERMISSIONS.UPDATE_PRICES, group: 'Inventory' },
  { label: 'Bulk Pricing', to: ROUTES.ADMIN_BULK_PRICING, icon: Tag, permission: PERMISSIONS.MANAGE_BULK_PRICING, group: 'Inventory' },
  { label: 'Inventory Overview', to: ROUTES.ADMIN_INVENTORY, icon: Boxes, permission: PERMISSIONS.MANAGE_INVENTORY, group: 'Inventory' },
  { label: 'Stock Batches', to: ROUTES.ADMIN_BATCHES, icon: Layers, permission: PERMISSIONS.MANAGE_INVENTORY, group: 'Inventory' },
  { label: 'Stock Movements', to: ROUTES.ADMIN_STOCK_MOVEMENTS, icon: ArrowLeftRight, permission: PERMISSIONS.MANAGE_INVENTORY, group: 'Inventory' },
  { label: 'Low-Stock Alerts', to: ROUTES.ADMIN_LOW_STOCK_ALERTS, icon: AlertTriangle, permission: PERMISSIONS.MANAGE_INVENTORY, group: 'Inventory' },
  { label: 'Stock Wastage', to: ROUTES.ADMIN_WASTAGE, icon: Trash2, permission: PERMISSIONS.RECORD_WASTAGE, group: 'Inventory' },
  { label: 'Customer Management', to: ROUTES.ADMIN_CUSTOMER_MANAGEMENT, icon: Users, permission: PERMISSIONS.MANAGE_CUSTOMERS, group: 'Customers' },
  { label: 'Credit Management', to: ROUTES.ADMIN_CREDIT_MANAGEMENT, icon: CreditCard, permission: PERMISSIONS.APPROVE_CUSTOMER_CREDIT, group: 'Customers' },
  { label: 'Customer Ledger', to: ROUTES.ADMIN_CUSTOMER_LEDGER, icon: Receipt, permission: PERMISSIONS.VIEW_CUSTOMER_LEDGER, group: 'Customers' },
  { label: 'Supplier Management', to: ROUTES.ADMIN_SUPPLIER_MANAGEMENT, icon: Store, permission: PERMISSIONS.MANAGE_SUPPLIERS, group: 'Suppliers' },
  { label: 'Supplier Ledger', to: ROUTES.ADMIN_SUPPLIER_LEDGER, icon: Receipt, permission: PERMISSIONS.VIEW_SUPPLIER_LEDGER, group: 'Suppliers' },
  { label: 'Payments & Aging', to: ROUTES.ADMIN_PAYMENTS, icon: Wallet, permission: PERMISSIONS.RECORD_CUSTOMER_PAYMENT, group: 'Finance' },
  { label: 'Online Payments', to: ROUTES.ADMIN_GATEWAY_PAYMENTS, icon: CreditCard, permission: PERMISSIONS.VIEW_PAYMENTS, group: 'Payments' },
  { label: 'Reconciliation', to: ROUTES.ADMIN_RECONCILIATION, icon: CheckSquare, permission: PERMISSIONS.RECONCILE_PAYMENTS, group: 'Payments' },
  { label: 'Refunds', to: ROUTES.ADMIN_REFUNDS, icon: RotateCcw, permission: PERMISSIONS.PROCESS_REFUNDS, group: 'Payments' },
  { label: 'GST Invoices', to: ROUTES.ADMIN_INVOICES, icon: FileText, permission: PERMISSIONS.MANAGE_INVOICES, group: 'Billing' },
  { label: 'GST & Tax Setup', to: ROUTES.ADMIN_GST_SETTINGS, icon: Settings, permission: PERMISSIONS.MANAGE_TAX_SETTINGS, group: 'Billing' },
  { label: 'Deliveries Queue', to: ROUTES.ADMIN_DELIVERIES, icon: Truck, permission: PERMISSIONS.ASSIGN_DELIVERIES, group: 'Delivery' },
  { label: 'Partner Fleet', to: ROUTES.ADMIN_DELIVERY_FLEET, icon: Users, permission: PERMISSIONS.MANAGE_DELIVERY_PARTNERS, group: 'Delivery' },
  { label: 'Partner Delivery Reports', to: ROUTES.ADMIN_DELIVERY_REPORTS, icon: FileSpreadsheet, permission: PERMISSIONS.VIEW_DELIVERY_REPORTS, group: 'Delivery' },
  { label: 'Delivery Partner KYC', to: ROUTES.ADMIN_DELIVERY_KYC, icon: ShieldCheck, permission: PERMISSIONS.VIEW_KYC_DOCUMENTS, group: 'Delivery' },
  { label: 'COD Settlements', to: ROUTES.ADMIN_COD_SETTLEMENTS, icon: IndianRupee, permission: PERMISSIONS.APPROVE_COD_SETTLEMENT, group: 'Delivery' },
  { label: 'Expenses', to: ROUTES.ADMIN_EXPENSES, icon: IndianRupee, permission: PERMISSIONS.MANAGE_EXPENSES, group: 'Finance' },
  { label: 'Profit and Loss', to: ROUTES.ADMIN_PROFIT_LOSS, icon: TrendingUp, permission: PERMISSIONS.VIEW_FINANCIAL_REPORTS, group: 'Finance' },
  { label: 'Business Reports', to: ROUTES.ADMIN_BUSINESS_REPORTS, icon: BarChart3, permission: PERMISSIONS.VIEW_FINANCIAL_REPORTS, group: 'Reports' },
  { label: 'Order Reports', to: ROUTES.ADMIN_ORDER_REPORTS, icon: BarChart3, permission: PERMISSIONS.VIEW_ORDER_REPORTS, group: 'Reports' },
  { label: 'Inventory Reports', to: ROUTES.ADMIN_INVENTORY_REPORTS, icon: BarChart3, permission: PERMISSIONS.VIEW_INVENTORY_REPORTS, group: 'Reports' },

  // Phase 9 Business Intelligence, Forecasting & Reports
  { label: 'Executive BI', to: ROUTES.ADMIN_BI_DASHBOARD, icon: TrendingUp, permission: PERMISSIONS.VIEW_BUSINESS_ANALYTICS, group: 'BI & Analytics' },
  { label: 'Sales Analytics', to: ROUTES.ADMIN_SALES_ANALYTICS, icon: BarChart3, permission: PERMISSIONS.VIEW_SALES_ANALYTICS, group: 'BI & Analytics' },
  { label: 'Product Analytics', to: ROUTES.ADMIN_PRODUCT_ANALYTICS, icon: Package, permission: PERMISSIONS.VIEW_SALES_ANALYTICS, group: 'BI & Analytics' },
  { label: 'Inventory Analytics', to: ROUTES.ADMIN_INVENTORY_ANALYTICS, icon: Boxes, permission: PERMISSIONS.VIEW_INVENTORY_ANALYTICS, group: 'BI & Analytics' },
  { label: 'Wastage Analytics', to: ROUTES.ADMIN_WASTAGE_ANALYTICS, icon: Trash2, permission: PERMISSIONS.VIEW_INVENTORY_ANALYTICS, group: 'BI & Analytics' },
  { label: 'Customer Analytics', to: ROUTES.ADMIN_CUSTOMER_ANALYTICS, icon: Users, permission: PERMISSIONS.VIEW_CUSTOMER_ANALYTICS, group: 'BI & Analytics' },
  { label: 'Supplier Scorecards', to: ROUTES.ADMIN_SUPPLIER_ANALYTICS, icon: Award, permission: PERMISSIONS.VIEW_SUPPLIER_ANALYTICS, group: 'BI & Analytics' },
  { label: 'Financial Analytics', to: ROUTES.ADMIN_FINANCIAL_ANALYTICS, icon: IndianRupee, permission: PERMISSIONS.VIEW_FINANCIAL_ANALYTICS, group: 'BI & Analytics' },
  { label: 'Payment Analytics', to: ROUTES.ADMIN_PAYMENT_ANALYTICS, icon: CreditCard, permission: PERMISSIONS.VIEW_PAYMENT_ANALYTICS, group: 'BI & Analytics' },
  { label: 'Delivery Analytics', to: ROUTES.ADMIN_DELIVERY_ANALYTICS, icon: Truck, permission: PERMISSIONS.VIEW_DELIVERY_ANALYTICS, group: 'BI & Analytics' },
  { label: 'Demand Forecasting', to: ROUTES.ADMIN_DEMAND_FORECASTING, icon: TrendingUp, permission: PERMISSIONS.VIEW_FORECASTS, group: 'AI & Forecasting' },
  { label: 'Price Forecasting', to: ROUTES.ADMIN_PRICE_FORECASTING, icon: IndianRupee, permission: PERMISSIONS.VIEW_FORECASTS, group: 'AI & Forecasting' },
  { label: 'Forecast Accuracy', to: ROUTES.ADMIN_FORECAST_ACCURACY, icon: CheckSquare, permission: PERMISSIONS.VIEW_FORECASTS, group: 'AI & Forecasting' },
  { label: 'Smart Replenishment', to: ROUTES.ADMIN_SMART_REPLENISHMENT, icon: ShoppingBag, permission: PERMISSIONS.VIEW_INVENTORY_ANALYTICS, group: 'AI & Forecasting' },
  { label: 'Inventory Risk', to: ROUTES.ADMIN_INVENTORY_RISK, icon: AlertTriangle, permission: PERMISSIONS.VIEW_INVENTORY_ANALYTICS, group: 'AI & Forecasting' },
  { label: 'Smart Alerts', to: ROUTES.ADMIN_SMART_ALERTS, icon: Bell, permission: PERMISSIONS.MANAGE_SMART_ALERTS, group: 'AI & Forecasting' },
  { label: 'Business Assistant', to: ROUTES.ADMIN_BUSINESS_ASSISTANT, icon: Bot, permission: PERMISSIONS.USE_BUSINESS_ASSISTANT, group: 'AI & Forecasting' },
  { label: 'Report Center', to: ROUTES.ADMIN_REPORT_CENTER, icon: FileSpreadsheet, permission: PERMISSIONS.GENERATE_REPORTS, group: 'Reports' },
  { label: 'Scheduled Reports', to: ROUTES.ADMIN_SCHEDULED_REPORTS, icon: Mail, permission: PERMISSIONS.MANAGE_REPORT_SCHEDULES, group: 'Reports' },
  { label: 'Analytics Jobs', to: ROUTES.ADMIN_ANALYTICS_JOBS, icon: History, permission: PERMISSIONS.VIEW_ANALYTICS_JOBS, group: 'BI & Analytics' },
];

export const ADMIN_NAV = [
  { label: 'Dashboard', to: ROUTES.ADMIN_DASHBOARD, icon: LayoutDashboard, end: true },
  { label: 'Manage Users', to: ROUTES.ADMIN_USERS, icon: Users, permission: PERMISSIONS.MANAGE_USERS, group: 'Operations' },
  { label: 'Supplier Approvals', to: ROUTES.ADMIN_SUPPLIERS, icon: UserCheck, permission: PERMISSIONS.APPROVE_SUPPLIERS, group: 'Operations' },
  { label: 'Delivery Approvals', to: ROUTES.ADMIN_DELIVERY_PARTNERS, icon: Truck, permission: PERMISSIONS.APPROVE_SUPPLIERS, group: 'Operations' },
  ...ERP_ADMIN_MODULES,
  { label: 'Profile', to: ROUTES.PROFILE, icon: User, end: true, permission: PERMISSIONS.MANAGE_OWN_PROFILE, group: 'Account' },
  { label: 'Account Security', to: ROUTES.PROFILE_SECURITY, icon: Shield, permission: PERMISSIONS.MANAGE_OWN_PROFILE, group: 'Account' },
  { label: 'Email Preferences', to: ROUTES.ACCOUNT_NOTIFICATIONS, icon: Bell, permission: PERMISSIONS.MANAGE_OWN_PROFILE, group: 'Account' },
];

export const SUPER_ADMIN_NAV = [
  { label: 'Dashboard', to: ROUTES.SUPER_ADMIN_DASHBOARD, icon: LayoutDashboard, end: true },
  { label: 'Manage Admins', to: ROUTES.SUPER_ADMIN_ADMINS, icon: ShieldCheck, permission: PERMISSIONS.MANAGE_ADMINS, group: 'Governance' },
  { label: 'Manage Users', to: ROUTES.ADMIN_USERS, icon: Users, permission: PERMISSIONS.MANAGE_USERS, group: 'Governance' },
  { label: 'Supplier Approvals', to: ROUTES.ADMIN_SUPPLIERS, icon: UserCheck, permission: PERMISSIONS.APPROVE_SUPPLIERS, group: 'Governance' },
  { label: 'Delivery Approvals', to: ROUTES.ADMIN_DELIVERY_PARTNERS, icon: Truck, permission: PERMISSIONS.APPROVE_SUPPLIERS, group: 'Governance' },
  { label: 'Security Audit Logs', to: ROUTES.SUPER_ADMIN_AUDIT_LOGS, icon: ScrollText, permission: PERMISSIONS.VIEW_PLATFORM_REPORTS, group: 'Governance' },
  { label: 'Email Service', to: ROUTES.SUPER_ADMIN_EMAIL_SERVICE, icon: Mail, permission: PERMISSIONS.VIEW_PLATFORM_REPORTS, group: 'Governance' },
  { label: 'System Health & MFA', to: ROUTES.SUPER_ADMIN_SYSTEM_HEALTH, icon: ShieldCheck, permission: PERMISSIONS.MANAGE_BUSINESS_SETTINGS, group: 'System Management' },
  { label: 'Business Settings', to: ROUTES.SUPER_ADMIN_BUSINESS_SETTINGS, icon: Settings, permission: PERMISSIONS.MANAGE_BUSINESS_SETTINGS, group: 'System Management' },
  ...ERP_ADMIN_MODULES,
  { label: 'My Profile', to: ROUTES.PROFILE, icon: User, end: true, permission: PERMISSIONS.MANAGE_OWN_PROFILE, group: 'Account' },
  { label: 'Account Security', to: ROUTES.PROFILE_SECURITY, icon: Shield, permission: PERMISSIONS.MANAGE_OWN_PROFILE, group: 'Account' },
  { label: 'Email Preferences', to: ROUTES.ACCOUNT_NOTIFICATIONS, icon: Bell, permission: PERMISSIONS.MANAGE_OWN_PROFILE, group: 'Account' },
];

function filterByPermissions(items, permissions = []) {
  if (!permissions || permissions.length === 0) {
    return items;
  }
  return items.filter((item) => !item.permission || permissions.includes(item.permission));
}

export function getNavConfigForRoles(roles = [], permissions = []) {
  for (const role of ROLE_PRIORITY) {
    if (!roles.includes(role)) continue;
    switch (role) {
      case ROLES.SUPER_ADMIN:
        return { roleLabel: 'Super Admin', navItems: filterByPermissions(SUPER_ADMIN_NAV, permissions) };
      case ROLES.ADMIN:
        return { roleLabel: 'Administrator', navItems: filterByPermissions(ADMIN_NAV, permissions) };
      case ROLES.CUSTOMER:
        return { roleLabel: 'Wholesale Buyer', navItems: filterByPermissions(CUSTOMER_NAV, permissions) };
      case ROLES.SUPPLIER:
        return { roleLabel: 'Supplier', navItems: filterByPermissions(SUPPLIER_NAV, permissions) };
      case ROLES.DELIVERY_PARTNER:
        return { roleLabel: 'Delivery Partner', navItems: filterByPermissions(DELIVERY_NAV, permissions) };
      default:
        break;
    }
  }
  return { roleLabel: 'Account', navItems: [] };
}
