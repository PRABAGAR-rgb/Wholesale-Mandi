import { lazy, Suspense } from 'react';
import { Navigate, Outlet, Route, Routes } from 'react-router-dom';
import MainLayout from '../components/layout/MainLayout';
import LoadingSpinner from '../components/common/LoadingSpinner';
import Home from '../pages/Home';
import Products from '../pages/Products';
import ProductDetails from '../pages/ProductDetails';
import Categories from '../pages/Categories';
import CategoryDetails from '../pages/CategoryDetails';
import SearchResults from '../pages/SearchResults';
import MarketPrices from '../pages/MarketPrices';
import Wishlist from '../pages/Wishlist';
import About from '../pages/About';
import Contact from '../pages/Contact';
import FAQ from '../pages/FAQ';
import PrivacyPolicy from '../pages/PrivacyPolicy';
import TermsAndConditions from '../pages/TermsAndConditions';
import ShippingPolicy from '../pages/ShippingPolicy';
import RefundPolicy from '../pages/RefundPolicy';
import WholesalePolicy from '../pages/WholesalePolicy';
import ServerError from '../pages/ServerError';
import Cart from '../pages/Cart';
import NotFound from '../pages/NotFound';
import AccessDenied from '../pages/AccessDenied';

import Login from '../pages/auth/Login';
import Register from '../pages/auth/Register';
import CustomerRegister from '../pages/auth/CustomerRegister';
import SupplierRegister from '../pages/auth/SupplierRegister';
import DeliveryRegister from '../pages/auth/DeliveryRegister';
import ForgotPassword from '../pages/auth/ForgotPassword';
import VerifyResetOtp from '../pages/auth/VerifyResetOtp';
import ResetPassword from '../pages/auth/ResetPassword';
import AcceptInvitation from '../pages/auth/AcceptInvitation';
import VerifyEmail from '../pages/auth/VerifyEmail';
import ChangePassword from '../pages/auth/ChangePassword';
import PendingApproval from '../pages/auth/PendingApproval';

import CustomerDashboard from '../pages/customer/CustomerDashboard';
import CustomerProfile from '../pages/customer/CustomerProfile';
import CheckoutPage from '../pages/customer/CheckoutPage';
import OrderSuccess from '../pages/customer/OrderSuccess';
import MyOrders from '../pages/customer/MyOrders';
import OrderDetails from '../pages/customer/OrderDetails';
import RequestQuotation from '../pages/customer/RequestQuotation';
import MyQuotations from '../pages/customer/MyQuotations';
import MyCreditAccount from '../pages/customer/MyCreditAccount';
import MyPaymentHistory from '../pages/customer/MyPaymentHistory';
import MyReturns from '../pages/customer/MyReturns';
import PaymentSuccess from '../pages/customer/PaymentSuccess';
import PaymentFailed from '../pages/customer/PaymentFailed';
import MyInvoices from '../pages/customer/MyInvoices';
import InvoiceDetails from '../pages/customer/InvoiceDetails';
import RefundStatus from '../pages/customer/RefundStatus';
import OrderTracking from '../pages/customer/OrderTracking';
import PurchaseAnalytics from '../pages/customer/PurchaseAnalytics';
import RecommendedProducts from '../pages/customer/RecommendedProducts';
import SupplierDashboard from '../pages/supplier/SupplierDashboard';
import MyProducts from '../pages/supplier/MyProducts';
import AddSupplierProduct from '../pages/supplier/AddSupplierProduct';
import EditSupplierProduct from '../pages/supplier/EditSupplierProduct';
import SupplierInventory from '../pages/supplier/SupplierInventory';
import SupplierPriceManagement from '../pages/supplier/SupplierPriceManagement';
import SupplierReports from '../pages/supplier/SupplierReports';
import SupplierOrders from '../pages/supplier/SupplierOrders';
import SupplierOrderDetails from '../pages/supplier/SupplierOrderDetails';
import SupplierPurchaseOrders from '../pages/supplier/SupplierPurchaseOrders';
import SupplierGoodsReceipts from '../pages/supplier/SupplierGoodsReceipts';
import SupplierPayments from '../pages/supplier/SupplierPayments';
import SupplierLedgerView from '../pages/supplier/SupplierLedger';
import SupplierPerformance from '../pages/supplier/SupplierPerformance';
import DeliveryDashboard from '../pages/delivery/DeliveryDashboard';
import MyAssignments from '../pages/delivery/MyAssignments';
import DeliveryDetails from '../pages/delivery/DeliveryDetails';
import DeliveryHistory from '../pages/delivery/DeliveryHistory';
import MyCodCollections from '../pages/delivery/MyCodCollections';
import DeliveryPerformance from '../pages/delivery/DeliveryPerformance';
const DeliveryReports = lazy(() => import('../pages/delivery/DeliveryReports'));

import AdminDashboard from '../pages/admin/AdminDashboard';
import BusinessDashboard from '../pages/admin/BusinessDashboard';
const BusinessIntelligence = lazy(() => import('../pages/admin/BusinessIntelligence'));
const SalesAnalytics = lazy(() => import('../pages/admin/SalesAnalytics'));
const ProductAnalytics = lazy(() => import('../pages/admin/ProductAnalytics'));
const InventoryAnalytics = lazy(() => import('../pages/admin/InventoryAnalytics'));
const WastageAnalytics = lazy(() => import('../pages/admin/WastageAnalytics'));
const CustomerAnalytics = lazy(() => import('../pages/admin/CustomerAnalytics'));
const SupplierAnalytics = lazy(() => import('../pages/admin/SupplierAnalytics'));
const FinancialAnalytics = lazy(() => import('../pages/admin/FinancialAnalytics'));
const PaymentAnalytics = lazy(() => import('../pages/admin/PaymentAnalytics'));
const DeliveryAnalytics = lazy(() => import('../pages/admin/DeliveryAnalytics'));
const DemandForecasting = lazy(() => import('../pages/admin/DemandForecasting'));
const PriceForecasting = lazy(() => import('../pages/admin/PriceForecasting'));
const ForecastAccuracy = lazy(() => import('../pages/admin/ForecastAccuracy'));
const SmartReplenishment = lazy(() => import('../pages/admin/SmartReplenishment'));
const InventoryRisk = lazy(() => import('../pages/admin/InventoryRisk'));
const SmartAlerts = lazy(() => import('../pages/admin/SmartAlerts'));
const AnalyticsJobs = lazy(() => import('../pages/admin/AnalyticsJobs'));
const BusinessAssistant = lazy(() => import('../pages/admin/BusinessAssistant'));
const ReportCenter = lazy(() => import('../pages/admin/ReportCenter'));
const ScheduledReports = lazy(() => import('../pages/admin/ScheduledReports'));
const AccountPrivacy = lazy(() => import('../pages/account/AccountPrivacy'));
const SystemHealthDashboard = lazy(() => import('../pages/superadmin/SystemHealthDashboard'));
import PurchaseManagement from '../pages/admin/PurchaseManagement';
import CreatePurchaseOrder from '../pages/admin/CreatePurchaseOrder';
import PurchaseOrderDetails from '../pages/admin/PurchaseOrderDetails';
import GoodsReceiptPage from '../pages/admin/GoodsReceiptPage';
import PurchaseReturnManagement from '../pages/admin/PurchaseReturnManagement';
import SupplierManagement from '../pages/admin/SupplierManagement';
import SupplierLedger from '../pages/admin/SupplierLedger';
import CustomerManagement from '../pages/admin/CustomerManagement';
import CreditManagement from '../pages/admin/CreditManagement';
import CustomerLedger from '../pages/admin/CustomerLedger';
import QuotationManagement from '../pages/admin/QuotationManagement';
import PaymentManagement from '../pages/admin/PaymentManagement';
import GatewayPaymentsManagement from '../pages/admin/GatewayPaymentsManagement';
import PaymentReconciliation from '../pages/admin/PaymentReconciliation';
import RefundManagement from '../pages/admin/RefundManagement';
import InvoiceManagement from '../pages/admin/InvoiceManagement';
import GstSettings from '../pages/admin/GstSettings';
const DeliveryManagement = lazy(() => import('../pages/admin/DeliveryManagement'));
const DeliveryFleetManagement = lazy(() => import('../pages/admin/DeliveryFleetManagement'));
const DeliveryPartnerKycManagement = lazy(() => import('../pages/admin/DeliveryPartnerKycManagement'));
const DeliveryPartnerKycReview = lazy(() => import('../pages/admin/DeliveryPartnerKycReview'));
import CodSettlementManagement from '../pages/admin/CodSettlementManagement';
import ExpenseManagement from '../pages/admin/ExpenseManagement';
import ReturnManagement from '../pages/admin/ReturnManagement';
import ProfitLossReport from '../pages/admin/ProfitLossReport';
import ManageUsers from '../pages/admin/ManageUsers';
import SupplierApprovals from '../pages/admin/SupplierApprovals';
import DeliveryApprovals from '../pages/admin/DeliveryApprovals';
import ProductManagement from '../pages/admin/ProductManagement';
import AddProduct from '../pages/admin/AddProduct';
import EditProduct from '../pages/admin/EditProduct';
import ProductApprovals from '../pages/admin/ProductApprovals';
import CategoryManagement from '../pages/admin/CategoryManagement';
import InventoryDashboard from '../pages/admin/InventoryDashboard';
import StockManagement from '../pages/admin/StockManagement';
import BatchManagement from '../pages/admin/BatchManagement';
import DailyPriceManagement from '../pages/admin/DailyPriceManagement';
import BulkPricingManagement from '../pages/admin/BulkPricingManagement';
import StockMovements from '../pages/admin/StockMovements';
import LowStockAlerts from '../pages/admin/LowStockAlerts';
import WastageManagement from '../pages/admin/WastageManagement';
import InventoryReports from '../pages/admin/InventoryReports';
import OrderManagement from '../pages/admin/OrderManagement';
import AdminOrderDetails from '../pages/admin/AdminOrderDetails';
import DeliveryZoneManagement from '../pages/admin/DeliveryZoneManagement';
import OrderReports from '../pages/admin/OrderReports';

import SuperAdminDashboard from '../pages/superadmin/SuperAdminDashboard';
import ManageAdmins from '../pages/superadmin/ManageAdmins';
import SecurityAuditLogs from '../pages/superadmin/SecurityAuditLogs';
import EmailDashboard from '../pages/super-admin/EmailDashboard';
import EmailLogs from '../pages/super-admin/EmailLogs';
import BusinessSettings from '../pages/superadmin/BusinessSettings';

import Profile from '../pages/profile/Profile';
import EditProfile from '../pages/profile/EditProfile';
import ManageAddresses from '../pages/profile/ManageAddresses';
import AccountSecurity from '../pages/profile/AccountSecurity';
import NotificationPreferences from '../pages/account/NotificationPreferences';

import ProtectedRoute from './ProtectedRoute';
import RoleRoute from './RoleRoute';
import PermissionRoute from './PermissionRoute';
import GuestRoute from './GuestRoute';
import { ROUTES } from '../constants/routes';
import { ROLES } from '../constants/roles';
import { PERMISSIONS } from '../constants/permissions';

function PublicShell() {
  return (
    <MainLayout>
      <Outlet />
    </MainLayout>
  );
}

/**
 * Central application route table enforcing per-tab authentication, role routes,
 * and granular permission routes alongside public catalogue views.
 */
export default function AppRoutes() {
  return (
    <Suspense fallback={<LoadingSpinner label="Loading workspace..." />}>
      <Routes>
        {/* Public Storefront Routes */}
      <Route element={<PublicShell />}>
        <Route path={ROUTES.HOME} element={<Home />} />
        <Route path={ROUTES.PRODUCTS} element={<Products />} />
        <Route path={ROUTES.PRODUCT_DETAILS} element={<ProductDetails />} />
        <Route path={ROUTES.CATEGORIES} element={<Categories />} />
        <Route path={ROUTES.CATEGORY_DETAILS} element={<CategoryDetails />} />
        <Route path={ROUTES.SEARCH} element={<SearchResults />} />
        <Route path={ROUTES.MARKET_PRICES} element={<MarketPrices />} />
        <Route path={ROUTES.WISHLIST} element={<Wishlist />} />
        <Route path={ROUTES.CART} element={<Cart />} />
        <Route path={ROUTES.ABOUT} element={<About />} />
        <Route path={ROUTES.CONTACT} element={<Contact />} />
        <Route path={ROUTES.FAQ} element={<FAQ />} />
        <Route path={ROUTES.PRIVACY_POLICY} element={<PrivacyPolicy />} />
        <Route path={ROUTES.TERMS} element={<TermsAndConditions />} />
        <Route path={ROUTES.SHIPPING_POLICY} element={<ShippingPolicy />} />
        <Route path={ROUTES.REFUND_POLICY} element={<RefundPolicy />} />
        <Route path={ROUTES.WHOLESALE_POLICY} element={<WholesalePolicy />} />
        <Route path={ROUTES.MAINTENANCE} element={<ServerError code="503" title="Scheduled Maintenance" />} />
        <Route path={ROUTES.SERVER_ERROR} element={<ServerError />} />
        <Route path={ROUTES.UNAUTHORIZED} element={<AccessDenied />} />
        <Route path="/access-denied" element={<AccessDenied />} />
      </Route>

      {/* Guest / Auth Routes */}
      <Route element={<GuestRoute />}>
        <Route path={ROUTES.LOGIN} element={<Login />} />
        <Route path={ROUTES.REGISTER} element={<Register />} />
        <Route path={ROUTES.REGISTER_CUSTOMER} element={<CustomerRegister />} />
        <Route path={ROUTES.REGISTER_SUPPLIER} element={<SupplierRegister />} />
        <Route path={ROUTES.REGISTER_DELIVERY} element={<DeliveryRegister />} />
      </Route>

      <Route path={ROUTES.FORGOT_PASSWORD} element={<ForgotPassword />} />
      <Route path={ROUTES.VERIFY_RESET_OTP} element={<VerifyResetOtp />} />
      <Route path={ROUTES.RESET_PASSWORD} element={<ResetPassword />} />
      <Route path={ROUTES.ACCEPT_INVITATION} element={<AcceptInvitation />} />
      <Route path={ROUTES.VERIFY_EMAIL} element={<VerifyEmail />} />
      <Route path={ROUTES.PENDING_APPROVAL} element={<PendingApproval />} />

      {/* Mandatory password-change accessible route */}
      <Route
        path={ROUTES.CHANGE_PASSWORD}
        element={
          <ProtectedRoute allowPasswordChange>
            <ChangePassword />
          </ProtectedRoute>
        }
      />

      {/* Authenticated Profile & Address Routes */}
      <Route element={<ProtectedRoute />}>
        <Route path={ROUTES.PROFILE} element={<Profile />} />
        <Route path={ROUTES.PROFILE_EDIT} element={<EditProfile />} />
        <Route path={ROUTES.PROFILE_ADDRESSES} element={<ManageAddresses />} />
        <Route path={ROUTES.PROFILE_SECURITY} element={<AccountSecurity />} />
        <Route path={ROUTES.ACCOUNT_NOTIFICATIONS} element={<NotificationPreferences />} />
        <Route path={ROUTES.ACCOUNT_PRIVACY} element={<AccountPrivacy />} />
      </Route>

      {/* Customer Routes */}
      <Route element={<RoleRoute allowedRoles={[ROLES.CUSTOMER]} />}>
        <Route element={<PublicShell />}>
          <Route
            path={ROUTES.CHECKOUT}
            element={
              <PermissionRoute requiredPermissions={[PERMISSIONS.PLACE_ORDERS]}>
                <CheckoutPage />
              </PermissionRoute>
            }
          />
          <Route
            path={ROUTES.ORDER_SUCCESS}
            element={
              <PermissionRoute requiredPermissions={[PERMISSIONS.VIEW_OWN_ORDERS]}>
                <OrderSuccess />
              </PermissionRoute>
            }
          />
        </Route>
        <Route path={ROUTES.CUSTOMER_DASHBOARD} element={<CustomerDashboard />} />
        <Route path={ROUTES.CUSTOMER_PROFILE} element={<CustomerProfile />} />
        <Route
          path={ROUTES.CUSTOMER_ORDERS}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.VIEW_OWN_ORDERS]}>
              <MyOrders />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.CUSTOMER_ORDER_DETAILS}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.VIEW_OWN_ORDERS]}>
              <OrderDetails />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.CUSTOMER_ORDER_TRACK}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.VIEW_OWN_ORDERS]}>
              <OrderTracking />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.CUSTOMER_REQUEST_QUOTATION}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.REQUEST_QUOTATION]}>
              <RequestQuotation />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.CUSTOMER_QUOTATIONS}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.REQUEST_QUOTATION]}>
              <MyQuotations />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.CUSTOMER_CREDIT}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.VIEW_CUSTOMER_LEDGER]}>
              <MyCreditAccount />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.CUSTOMER_PAYMENTS}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.VIEW_CUSTOMER_LEDGER]}>
              <MyPaymentHistory />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.CUSTOMER_PAYMENT_SUCCESS}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.VIEW_OWN_ORDERS]}>
              <PaymentSuccess />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.CUSTOMER_PAYMENT_FAILED}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.VIEW_OWN_ORDERS]}>
              <PaymentFailed />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.CUSTOMER_INVOICES}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.VIEW_OWN_ORDERS]}>
              <MyInvoices />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.CUSTOMER_INVOICE_DETAILS}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.VIEW_OWN_ORDERS]}>
              <InvoiceDetails />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.CUSTOMER_REFUNDS}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.MANAGE_RETURNS]}>
              <RefundStatus />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.CUSTOMER_RETURNS}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.MANAGE_RETURNS]}>
              <MyReturns />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.CUSTOMER_PURCHASE_ANALYTICS}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.VIEW_OWN_ANALYTICS]}>
              <PurchaseAnalytics />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.CUSTOMER_RECOMMENDATIONS}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.VIEW_OWN_ANALYTICS]}>
              <RecommendedProducts />
            </PermissionRoute>
          }
        />
      </Route>

      {/* Supplier Routes */}
      <Route element={<RoleRoute allowedRoles={[ROLES.SUPPLIER]} />}>
        <Route path={ROUTES.SUPPLIER_DASHBOARD} element={<SupplierDashboard />} />
        <Route
          path={ROUTES.SUPPLIER_PRODUCTS}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.MANAGE_OWN_PRODUCTS]}>
              <MyProducts />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.SUPPLIER_ADD_PRODUCT}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.MANAGE_OWN_PRODUCTS]}>
              <AddSupplierProduct />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.SUPPLIER_EDIT_PRODUCT}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.MANAGE_OWN_PRODUCTS]}>
              <EditSupplierProduct />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.SUPPLIER_INVENTORY}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.MANAGE_OWN_INVENTORY]}>
              <SupplierInventory />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.SUPPLIER_PRICES}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.UPDATE_OWN_PRICES]}>
              <SupplierPriceManagement />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.SUPPLIER_REPORTS}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.VIEW_OWN_INVENTORY_REPORTS]}>
              <SupplierReports />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.SUPPLIER_ORDERS}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.MANAGE_OWN_SUPPLIER_ORDERS]}>
              <SupplierOrders />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.SUPPLIER_ORDER_DETAILS}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.MANAGE_OWN_SUPPLIER_ORDERS]}>
              <SupplierOrderDetails />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.SUPPLIER_PURCHASES}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.MANAGE_OWN_SUPPLIER_ORDERS]}>
              <SupplierPurchaseOrders />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.SUPPLIER_GOODS_RECEIPTS}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.MANAGE_OWN_SUPPLIER_ORDERS]}>
              <SupplierGoodsReceipts />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.SUPPLIER_PAYMENTS}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.VIEW_SUPPLIER_LEDGER]}>
              <SupplierPayments />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.SUPPLIER_LEDGER}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.VIEW_SUPPLIER_LEDGER]}>
              <SupplierLedgerView />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.SUPPLIER_PERFORMANCE}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.MANAGE_OWN_SUPPLIER_ORDERS]}>
              <SupplierPerformance />
            </PermissionRoute>
          }
        />
      </Route>

      {/* Delivery Partner Routes */}
      <Route element={<RoleRoute allowedRoles={[ROLES.DELIVERY_PARTNER]} />}>
        <Route path={ROUTES.DELIVERY_DASHBOARD} element={<DeliveryDashboard />} />
        <Route
          path={ROUTES.DELIVERY_ASSIGNMENTS}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.UPDATE_ASSIGNED_DELIVERY]}>
              <MyAssignments />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.DELIVERY_DETAILS}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.UPDATE_ASSIGNED_DELIVERY]}>
              <DeliveryDetails />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.DELIVERY_HISTORY}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.UPDATE_ASSIGNED_DELIVERY]}>
              <DeliveryHistory />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.DELIVERY_COD_COLLECTIONS}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.RECORD_COD_COLLECTION]}>
              <MyCodCollections />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.DELIVERY_REPORTS}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.UPDATE_ASSIGNED_DELIVERY]}>
              <DeliveryReports />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.DELIVERY_PERFORMANCE}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.VIEW_OWN_ANALYTICS]}>
              <DeliveryPerformance />
            </PermissionRoute>
          }
        />
        <Route path="/delivery/vehicle" element={<Navigate to={ROUTES.PROFILE} replace />} />
        <Route path="/delivery/vehicle-details" element={<Navigate to={ROUTES.PROFILE} replace />} />
      </Route>

      {/* Admin Routes (accessible to ADMIN and SUPER_ADMIN) */}
      <Route element={<RoleRoute allowedRoles={[ROLES.ADMIN, ROLES.SUPER_ADMIN]} />}>
        <Route path={ROUTES.ADMIN_DASHBOARD} element={<AdminDashboard />} />
        <Route
          path={ROUTES.ADMIN_USERS}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.MANAGE_USERS]}>
              <ManageUsers />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.ADMIN_SUPPLIERS}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.APPROVE_SUPPLIERS]}>
              <SupplierApprovals />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.ADMIN_DELIVERY_PARTNERS}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.APPROVE_SUPPLIERS]}>
              <DeliveryApprovals />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.ADMIN_PRODUCTS}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.MANAGE_PRODUCTS]}>
              <ProductManagement />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.ADMIN_ADD_PRODUCT}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.MANAGE_PRODUCTS]}>
              <AddProduct />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.ADMIN_EDIT_PRODUCT}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.MANAGE_PRODUCTS]}>
              <EditProduct />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.ADMIN_PRODUCT_APPROVALS}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.APPROVE_PRODUCTS]}>
              <ProductApprovals />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.ADMIN_CATEGORIES}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.MANAGE_CATEGORIES]}>
              <CategoryManagement />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.ADMIN_INVENTORY}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.MANAGE_INVENTORY]}>
              <InventoryDashboard />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.ADMIN_STOCK_MANAGEMENT}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.MANAGE_INVENTORY]}>
              <StockManagement />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.ADMIN_BATCHES}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.MANAGE_INVENTORY]}>
              <BatchManagement />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.ADMIN_DAILY_PRICES}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.UPDATE_PRICES]}>
              <DailyPriceManagement />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.ADMIN_BULK_PRICING}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.MANAGE_BULK_PRICING]}>
              <BulkPricingManagement />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.ADMIN_STOCK_MOVEMENTS}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.MANAGE_INVENTORY]}>
              <StockMovements />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.ADMIN_LOW_STOCK_ALERTS}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.MANAGE_INVENTORY]}>
              <LowStockAlerts />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.ADMIN_WASTAGE}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.RECORD_WASTAGE]}>
              <WastageManagement />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.ADMIN_INVENTORY_REPORTS}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.VIEW_INVENTORY_REPORTS]}>
              <InventoryReports />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.ADMIN_ORDERS}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.MANAGE_ORDERS]}>
              <OrderManagement />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.ADMIN_ORDER_DETAILS}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.MANAGE_ORDERS]}>
              <AdminOrderDetails />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.ADMIN_DELIVERY_ZONES}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.MANAGE_DELIVERY_ZONES]}>
              <DeliveryZoneManagement />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.ADMIN_ORDER_REPORTS}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.VIEW_ORDER_REPORTS]}>
              <OrderReports />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.ADMIN_BUSINESS_DASHBOARD}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.VIEW_FINANCIAL_REPORTS]}>
              <BusinessDashboard />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.ADMIN_PURCHASES}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.MANAGE_PURCHASES]}>
              <PurchaseManagement />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.ADMIN_CREATE_PURCHASE}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.MANAGE_PURCHASES]}>
              <CreatePurchaseOrder />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.ADMIN_PURCHASE_DETAILS}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.MANAGE_PURCHASES]}>
              <PurchaseOrderDetails />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.ADMIN_GOODS_RECEIPTS}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.RECEIVE_GOODS]}>
              <GoodsReceiptPage />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.ADMIN_PURCHASE_RETURNS}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.MANAGE_RETURNS]}>
              <PurchaseReturnManagement />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.ADMIN_SUPPLIER_MANAGEMENT}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.MANAGE_SUPPLIERS]}>
              <SupplierManagement />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.ADMIN_SUPPLIER_LEDGER}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.VIEW_SUPPLIER_LEDGER]}>
              <SupplierLedger />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.ADMIN_CUSTOMER_MANAGEMENT}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.MANAGE_CUSTOMERS]}>
              <CustomerManagement />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.ADMIN_CREDIT_MANAGEMENT}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.APPROVE_CUSTOMER_CREDIT]}>
              <CreditManagement />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.ADMIN_CUSTOMER_LEDGER}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.VIEW_CUSTOMER_LEDGER]}>
              <CustomerLedger />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.ADMIN_QUOTATIONS}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.MANAGE_QUOTATIONS]}>
              <QuotationManagement />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.ADMIN_PAYMENTS}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.RECORD_CUSTOMER_PAYMENT, PERMISSIONS.RECORD_SUPPLIER_PAYMENT]}>
              <PaymentManagement />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.ADMIN_GATEWAY_PAYMENTS}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.VIEW_PAYMENTS]}>
              <GatewayPaymentsManagement />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.ADMIN_RECONCILIATION}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.RECONCILE_PAYMENTS]}>
              <PaymentReconciliation />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.ADMIN_REFUNDS}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.PROCESS_REFUNDS]}>
              <RefundManagement />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.ADMIN_INVOICES}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.MANAGE_INVOICES]}>
              <InvoiceManagement />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.ADMIN_INVOICE_DETAILS}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.MANAGE_INVOICES]}>
              <InvoiceDetails adminView />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.ADMIN_GST_SETTINGS}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.MANAGE_TAX_SETTINGS]}>
              <GstSettings />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.ADMIN_DELIVERIES}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.ASSIGN_DELIVERIES]}>
              <DeliveryManagement />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.ADMIN_DELIVERY_FLEET}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.MANAGE_DELIVERY_PARTNERS]}>
              <DeliveryFleetManagement />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.ADMIN_DELIVERY_REPORTS}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.VIEW_DELIVERY_REPORTS]}>
              <DeliveryReports adminMode />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.ADMIN_DELIVERY_KYC}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.VIEW_KYC_DOCUMENTS]}>
              <DeliveryPartnerKycManagement />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.ADMIN_DELIVERY_KYC_REVIEW}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.VIEW_KYC_DOCUMENTS]}>
              <DeliveryPartnerKycReview />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.ADMIN_COD_SETTLEMENTS}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.APPROVE_COD_SETTLEMENT]}>
              <CodSettlementManagement />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.ADMIN_EXPENSES}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.MANAGE_EXPENSES]}>
              <ExpenseManagement />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.ADMIN_RETURNS}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.MANAGE_RETURNS]}>
              <ReturnManagement />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.ADMIN_PROFIT_LOSS}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.VIEW_FINANCIAL_REPORTS]}>
              <ProfitLossReport />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.ADMIN_BUSINESS_REPORTS}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.VIEW_FINANCIAL_REPORTS]}>
              <ProfitLossReport />
            </PermissionRoute>
          }
        />

        {/* Phase 9 Business Intelligence, Forecasting & Reports */}
        <Route
          path={ROUTES.ADMIN_BI_DASHBOARD}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.VIEW_BUSINESS_ANALYTICS]}>
              <BusinessIntelligence />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.ADMIN_SALES_ANALYTICS}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.VIEW_SALES_ANALYTICS]}>
              <SalesAnalytics />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.ADMIN_PRODUCT_ANALYTICS}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.VIEW_SALES_ANALYTICS]}>
              <ProductAnalytics />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.ADMIN_INVENTORY_ANALYTICS}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.VIEW_INVENTORY_ANALYTICS]}>
              <InventoryAnalytics />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.ADMIN_WASTAGE_ANALYTICS}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.VIEW_INVENTORY_ANALYTICS]}>
              <WastageAnalytics />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.ADMIN_CUSTOMER_ANALYTICS}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.VIEW_CUSTOMER_ANALYTICS]}>
              <CustomerAnalytics />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.ADMIN_SUPPLIER_ANALYTICS}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.VIEW_SUPPLIER_ANALYTICS]}>
              <SupplierAnalytics />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.ADMIN_FINANCIAL_ANALYTICS}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.VIEW_FINANCIAL_ANALYTICS]}>
              <FinancialAnalytics />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.ADMIN_PAYMENT_ANALYTICS}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.VIEW_PAYMENT_ANALYTICS]}>
              <PaymentAnalytics />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.ADMIN_DELIVERY_ANALYTICS}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.VIEW_DELIVERY_ANALYTICS]}>
              <DeliveryAnalytics />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.ADMIN_DEMAND_FORECASTING}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.VIEW_FORECASTS]}>
              <DemandForecasting />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.ADMIN_PRICE_FORECASTING}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.VIEW_FORECASTS]}>
              <PriceForecasting />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.ADMIN_FORECAST_ACCURACY}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.VIEW_FORECASTS]}>
              <ForecastAccuracy />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.ADMIN_SMART_REPLENISHMENT}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.VIEW_INVENTORY_ANALYTICS]}>
              <SmartReplenishment />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.ADMIN_INVENTORY_RISK}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.VIEW_INVENTORY_ANALYTICS]}>
              <InventoryRisk />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.ADMIN_SMART_ALERTS}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.MANAGE_SMART_ALERTS]}>
              <SmartAlerts />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.ADMIN_ANALYTICS_JOBS}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.VIEW_ANALYTICS_JOBS]}>
              <AnalyticsJobs />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.ADMIN_BUSINESS_ASSISTANT}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.USE_BUSINESS_ASSISTANT]}>
              <BusinessAssistant />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.ADMIN_REPORT_CENTER}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.GENERATE_REPORTS]}>
              <ReportCenter />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.ADMIN_SCHEDULED_REPORTS}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.MANAGE_REPORT_SCHEDULES]}>
              <ScheduledReports />
            </PermissionRoute>
          }
        />
      </Route>

      {/* Super Admin Routes */}
      <Route element={<RoleRoute allowedRoles={[ROLES.SUPER_ADMIN]} />}>
        <Route path={ROUTES.SUPER_ADMIN_DASHBOARD} element={<SuperAdminDashboard />} />
        <Route
          path={ROUTES.SUPER_ADMIN_ADMINS}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.MANAGE_ADMINS]}>
              <ManageAdmins />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.SUPER_ADMIN_AUDIT_LOGS}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.VIEW_PLATFORM_REPORTS]}>
              <SecurityAuditLogs />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.SUPER_ADMIN_EMAIL_SERVICE}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.VIEW_PLATFORM_REPORTS]}>
              <EmailDashboard />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.SUPER_ADMIN_EMAIL_LOGS}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.VIEW_PLATFORM_REPORTS]}>
              <EmailLogs />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.SUPER_ADMIN_BUSINESS_SETTINGS}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.MANAGE_BUSINESS_SETTINGS]}>
              <BusinessSettings />
            </PermissionRoute>
          }
        />
        <Route
          path={ROUTES.SUPER_ADMIN_SYSTEM_HEALTH}
          element={
            <PermissionRoute requiredPermissions={[PERMISSIONS.MANAGE_BUSINESS_SETTINGS]}>
              <SystemHealthDashboard />
            </PermissionRoute>
          }
        />
      </Route>

      <Route
        path="*"
        element={
          <MainLayout>
            <NotFound />
          </MainLayout>
        }
      />
    </Routes>
    </Suspense>
  );
}
