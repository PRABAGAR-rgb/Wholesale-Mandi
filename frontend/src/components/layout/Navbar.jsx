import { useState } from 'react';
import { Link, NavLink, useNavigate } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { changeAppLanguage } from '../../i18n/i18n';
import {
  ChevronDown,
  Heart,
  LayoutDashboard,
  Leaf,
  LogOut,
  MapPin,
  Menu,
  Search,
  Shield,
  ShoppingCart,
  User,
  UserPlus,
  X,
} from 'lucide-react';
import { BRAND, NAV_LINKS } from '../../constants';
import { ROUTES } from '../../constants/routes';
import { ROLES } from '../../constants/roles';
import { useAuth } from '../../hooks/useAuth';
import { useCart } from '../../hooks/useCart';
import { useWishlist } from '../../hooks/useWishlist';
import AnnouncementBar from './AnnouncementBar';
import ProductSearch from '../products/ProductSearch';
import CartPreview from '../cart/CartPreview';
import ProfileAvatar from '../profile/ProfileAvatar';

export default function Navbar() {
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);
  const [mobileSearchOpen, setMobileSearchOpen] = useState(false);
  const [profileMenuOpen, setProfileMenuOpen] = useState(false);
  const [cartPreviewOpen, setCartPreviewOpen] = useState(false);

  const navigate = useNavigate();
  const { i18n } = useTranslation();
  const { user, isAuthenticated, hasRole, logout, getDefaultDashboardPath } = useAuth();
  const { itemCount: cartCount } = useCart();
  const { count: wishlistCount } = useWishlist();

  const isCustomer = hasRole(ROLES.CUSTOMER);
  const showShoppingActions = !isAuthenticated || isCustomer;
  const dashboardPath = getDefaultDashboardPath();

  const handleLogout = async () => {
    setProfileMenuOpen(false);
    setMobileMenuOpen(false);
    await logout();
    navigate(ROUTES.HOME);
  };

  return (
    <header className="sticky top-0 z-40 w-full bg-white shadow-sm">
      <AnnouncementBar />

      <nav aria-label="Primary Navigation" className="border-b border-gray-100 bg-white/95 backdrop-blur">
        <div className="mx-auto flex h-16 max-w-7xl items-center justify-between gap-3 px-4 sm:px-6 lg:px-8">
          <Link
            to={ROUTES.HOME}
            onClick={() => setMobileMenuOpen(false)}
            className="inline-flex shrink-0 items-center gap-2.5 rounded-lg focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
          >
            <span className="flex h-9 w-9 items-center justify-center rounded-xl bg-primary text-white shadow-sm">
              <Leaf className="h-5 w-5 text-secondary" aria-hidden="true" />
            </span>
            <div className="leading-tight">
              <span className="block font-display text-lg font-bold tracking-tight text-primary">
                {BRAND.name}
              </span>
              <span className="hidden text-[11px] font-medium text-muted sm:block">
                Wholesale Marketplace
              </span>
            </div>
          </Link>

          {/* Desktop Search Bar */}
          <div className="hidden max-w-md flex-1 lg:block">
            <ProductSearch />
          </div>

          {/* Desktop Links */}
          <div className="hidden items-center gap-0.5 xl:flex">
            {NAV_LINKS.map((item) => (
              <NavLink
                key={item.to}
                to={item.to}
                end={item.to === ROUTES.HOME}
                className={({ isActive }) =>
                  `rounded-lg px-2.5 py-2 text-sm font-medium whitespace-nowrap transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary ${
                    isActive
                      ? 'bg-mint-bg font-semibold text-primary'
                      : 'text-dark hover:bg-gray-50 hover:text-primary'
                  }`
                }
              >
                {item.label}
              </NavLink>
            ))}
          </div>

          {/* Right Actions */}
          <div className="flex items-center gap-1.5 sm:gap-2">
            <select
              aria-label="Select language"
              value={i18n?.language || 'en'}
              onChange={(e) => changeAppLanguage(e.target.value)}
              className="rounded-lg border border-gray-200 bg-white px-2 py-1 text-xs font-semibold text-dark focus:border-primary focus:outline-none"
            >
              <option value="en">EN</option>
              <option value="ta">தமிழ்</option>
              <option value="hi">हिन्दी</option>
            </select>
            <button
              type="button"
              onClick={() => setMobileSearchOpen((prev) => !prev)}
              aria-label="Toggle search bar"
              aria-expanded={mobileSearchOpen}
              className="inline-flex h-10 w-10 items-center justify-center rounded-xl text-dark transition hover:bg-mint-bg hover:text-primary lg:hidden"
            >
              <Search className="h-5 w-5" aria-hidden="true" />
            </button>

            {showShoppingActions && (
              <>
                <Link
                  to={ROUTES.WISHLIST}
                  aria-label="Wishlist"
                  className="relative inline-flex h-10 w-10 items-center justify-center rounded-xl text-dark transition hover:bg-mint-bg hover:text-primary focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
                >
                  <Heart className="h-5 w-5" aria-hidden="true" />
                  {wishlistCount > 0 && (
                    <span className="absolute right-1 top-1 flex h-4 min-w-4 items-center justify-center rounded-full bg-danger px-1 text-[10px] font-bold text-white">
                      {wishlistCount}
                    </span>
                  )}
                </Link>

                <div className="relative">
                  <button
                    type="button"
                    onClick={() => setCartPreviewOpen((prev) => !prev)}
                    aria-label="Shopping cart preview"
                    aria-expanded={cartPreviewOpen}
                    className="relative inline-flex h-10 w-10 items-center justify-center rounded-xl text-dark transition hover:bg-mint-bg hover:text-primary focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
                  >
                    <ShoppingCart className="h-5 w-5" aria-hidden="true" />
                    {cartCount > 0 && (
                      <span className="absolute right-1 top-1 flex h-4 min-w-4 items-center justify-center rounded-full bg-accent px-1 text-[10px] font-bold text-white">
                        {cartCount}
                      </span>
                    )}
                  </button>
                  <CartPreview isOpen={cartPreviewOpen} onClose={() => setCartPreviewOpen(false)} />
                </div>
              </>
            )}

            {!isAuthenticated ? (
              <div className="hidden items-center gap-2 sm:flex">
                <Link
                  to={ROUTES.REGISTER}
                  className="inline-flex items-center gap-1.5 rounded-xl border border-emerald-200 bg-white px-3 py-2 text-sm font-semibold text-primary transition hover:bg-mint-bg"
                >
                  <UserPlus className="h-4 w-4" aria-hidden="true" />
                  Register
                </Link>
                <Link
                  to={ROUTES.LOGIN}
                  className="inline-flex items-center gap-1.5 rounded-xl bg-primary px-3.5 py-2 text-sm font-semibold text-white shadow-sm transition hover:bg-primary-dark"
                >
                  <User className="h-4 w-4" aria-hidden="true" />
                  Login
                </Link>
              </div>
            ) : (
              <div className="relative hidden sm:block">
                <button
                  type="button"
                  onClick={() => setProfileMenuOpen((p) => !p)}
                  aria-expanded={profileMenuOpen}
                  className="inline-flex items-center gap-2 rounded-xl border border-emerald-200 bg-mint-bg/60 px-3 py-1.5 text-sm font-semibold text-dark transition hover:bg-mint-bg cursor-pointer"
                >
                  <ProfileAvatar src={user?.profileImageUrl} fullName={user?.fullName} size="sm" />
                  <span className="max-w-[110px] truncate">{user?.fullName}</span>
                  <ChevronDown className="h-4 w-4 text-muted" aria-hidden="true" />
                </button>

                {profileMenuOpen && (
                  <div className="absolute right-0 mt-2 w-56 rounded-2xl border border-gray-100 bg-white p-1.5 shadow-xl">
                    <Link
                      to={dashboardPath}
                      onClick={() => setProfileMenuOpen(false)}
                      className="flex items-center gap-2 rounded-xl px-3 py-2 text-xs font-semibold text-primary hover:bg-mint-bg"
                    >
                      <LayoutDashboard className="h-4 w-4" aria-hidden="true" />
                      My Dashboard
                    </Link>
                    <Link
                      to={ROUTES.PROFILE}
                      onClick={() => setProfileMenuOpen(false)}
                      className="flex items-center gap-2 rounded-xl px-3 py-2 text-xs font-medium text-dark hover:bg-mint-bg"
                    >
                      <User className="h-4 w-4" aria-hidden="true" />
                      My Profile
                    </Link>
                    {isCustomer && (
                      <>
                        <Link
                          to={ROUTES.WISHLIST}
                          onClick={() => setProfileMenuOpen(false)}
                          className="flex items-center gap-2 rounded-xl px-3 py-2 text-xs font-medium text-dark hover:bg-mint-bg"
                        >
                          <Heart className="h-4 w-4" aria-hidden="true" />
                          Saved Wishlist
                        </Link>
                        <Link
                          to={ROUTES.PROFILE_ADDRESSES}
                          onClick={() => setProfileMenuOpen(false)}
                          className="flex items-center gap-2 rounded-xl px-3 py-2 text-xs font-medium text-dark hover:bg-mint-bg"
                        >
                          <MapPin className="h-4 w-4" aria-hidden="true" />
                          Saved Addresses
                        </Link>
                      </>
                    )}
                    <Link
                      to={ROUTES.PROFILE_SECURITY}
                      onClick={() => setProfileMenuOpen(false)}
                      className="flex items-center gap-2 rounded-xl px-3 py-2 text-xs font-medium text-dark hover:bg-mint-bg"
                    >
                      <Shield className="h-4 w-4" aria-hidden="true" />
                      Account Security
                    </Link>
                    <button
                      type="button"
                      onClick={handleLogout}
                      className="mt-1 flex w-full items-center gap-2 rounded-xl px-3 py-2 text-xs font-semibold text-danger hover:bg-red-50 cursor-pointer"
                    >
                      <LogOut className="h-4 w-4" aria-hidden="true" />
                      Logout
                    </button>
                  </div>
                )}
              </div>
            )}

            <button
              type="button"
              onClick={() => setMobileMenuOpen((prev) => !prev)}
              aria-label={mobileMenuOpen ? 'Close navigation menu' : 'Open navigation menu'}
              aria-expanded={mobileMenuOpen}
              className="inline-flex h-10 w-10 items-center justify-center rounded-xl text-dark transition hover:bg-mint-bg hover:text-primary xl:hidden cursor-pointer"
            >
              {mobileMenuOpen ? <X className="h-5 w-5" aria-hidden="true" /> : <Menu className="h-5 w-5" aria-hidden="true" />}
            </button>
          </div>
        </div>

        {/* Tablet/Desktop compact sub-bar when xl links hidden */}
        <div className="hidden border-t border-gray-100 bg-surface/60 px-4 py-1.5 lg:block xl:hidden">
          <div className="mx-auto flex max-w-7xl items-center justify-center gap-2">
            {NAV_LINKS.map((item) => (
              <NavLink
                key={item.to}
                to={item.to}
                end={item.to === ROUTES.HOME}
                className={({ isActive }) =>
                  `rounded-lg px-3 py-1 text-xs font-semibold transition ${
                    isActive ? 'bg-mint-bg text-primary' : 'text-dark hover:text-primary'
                  }`
                }
              >
                {item.label}
              </NavLink>
            ))}
          </div>
        </div>

        {/* Mobile Search Bar */}
        {mobileSearchOpen && (
          <div className="border-t border-gray-100 bg-mint-bg/60 px-4 py-3 lg:hidden">
            <ProductSearch onNavigate={() => setMobileSearchOpen(false)} />
          </div>
        )}

        {/* Mobile Menu */}
        {mobileMenuOpen && (
          <div className="border-t border-gray-100 bg-white px-4 pb-4 pt-2 xl:hidden">
            <div className="flex flex-col gap-1">
              {NAV_LINKS.map((item) => (
                <NavLink
                  key={item.to}
                  to={item.to}
                  end={item.to === ROUTES.HOME}
                  onClick={() => setMobileMenuOpen(false)}
                  className={({ isActive }) =>
                    `rounded-xl px-3.5 py-2.5 text-sm font-medium transition-colors ${
                      isActive
                        ? 'bg-mint-bg font-semibold text-primary'
                        : 'text-dark hover:bg-gray-50 hover:text-primary'
                    }`
                  }
                >
                  {item.label}
                </NavLink>
              ))}

              <div className="mt-2 space-y-2 border-t border-gray-100 pt-3">
                {!isAuthenticated ? (
                  <>
                    <Link
                      to={ROUTES.LOGIN}
                      onClick={() => setMobileMenuOpen(false)}
                      className="flex w-full items-center justify-center gap-2 rounded-xl bg-primary px-4 py-2.5 text-sm font-semibold text-white"
                    >
                      <User className="h-4 w-4" aria-hidden="true" />
                      Login
                    </Link>
                    <Link
                      to={ROUTES.REGISTER}
                      onClick={() => setMobileMenuOpen(false)}
                      className="flex w-full items-center justify-center gap-2 rounded-xl border border-emerald-200 px-4 py-2.5 text-sm font-semibold text-primary"
                    >
                      <UserPlus className="h-4 w-4" aria-hidden="true" />
                      Register
                    </Link>
                  </>
                ) : (
                  <>
                    <Link
                      to={dashboardPath}
                      onClick={() => setMobileMenuOpen(false)}
                      className="flex w-full items-center justify-center gap-2 rounded-xl bg-primary px-4 py-2.5 text-sm font-semibold text-white"
                    >
                      <LayoutDashboard className="h-4 w-4" aria-hidden="true" />
                      My Dashboard
                    </Link>
                    <Link
                      to={ROUTES.PROFILE}
                      onClick={() => setMobileMenuOpen(false)}
                      className="flex w-full items-center justify-center gap-2 rounded-xl border border-gray-200 px-4 py-2.5 text-sm font-semibold text-dark"
                    >
                      <User className="h-4 w-4" aria-hidden="true" />
                      My Profile
                    </Link>
                    <button
                      type="button"
                      onClick={handleLogout}
                      className="flex w-full items-center justify-center gap-2 rounded-xl bg-red-50 px-4 py-2.5 text-sm font-semibold text-danger cursor-pointer"
                    >
                      <LogOut className="h-4 w-4" aria-hidden="true" />
                      Logout
                    </button>
                  </>
                )}
              </div>
            </div>
          </div>
        )}
      </nav>
    </header>
  );
}
