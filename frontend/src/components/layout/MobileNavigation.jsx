import { NavLink } from 'react-router-dom';
import { Home, Search, ShoppingBag, ShoppingCart, User } from 'lucide-react';
import { ROUTES } from '../../constants/routes';
import { useAuth } from '../../hooks/useAuth';
import { useCart } from '../../hooks/useCart';

export default function MobileNavigation() {
  const { isAuthenticated, getDefaultDashboardPath } = useAuth();
  const { itemCount } = useCart();

  const accountPath = isAuthenticated ? getDefaultDashboardPath() : ROUTES.LOGIN;

  const items = [
    { to: ROUTES.HOME, label: 'Home', icon: Home },
    { to: ROUTES.PRODUCTS, label: 'Shop', icon: ShoppingBag },
    { to: ROUTES.SEARCH, label: 'Search', icon: Search },
    { to: ROUTES.CART, label: 'Cart', icon: ShoppingCart, badge: itemCount },
    { to: accountPath, label: 'Account', icon: User },
  ];

  return (
    <nav
      aria-label="Mobile Bottom Navigation"
      className="fixed bottom-0 left-0 right-0 z-40 border-t border-gray-200 bg-white/95 backdrop-blur md:hidden"
    >
      <div className="grid grid-cols-5">
        {items.map((item) => {
          const IconComponent = item.icon;
          return (
            <NavLink
              key={item.label}
              to={item.to}
              end={item.to === ROUTES.HOME}
              className={({ isActive }) =>
                `relative flex flex-col items-center justify-center gap-0.5 py-2 text-[11px] font-medium transition ${
                  isActive ? 'text-primary font-semibold' : 'text-muted'
                }`
              }
            >
              <div className="relative">
                <IconComponent className="h-5 w-5" aria-hidden="true" />
                {item.badge > 0 && (
                  <span className="absolute -right-2 -top-1.5 flex h-4 min-w-4 items-center justify-center rounded-full bg-accent px-1 text-[10px] font-bold text-white">
                    {item.badge}
                  </span>
                )}
              </div>
              <span>{item.label}</span>
            </NavLink>
          );
        })}
      </div>
    </nav>
  );
}
