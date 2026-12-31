import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import DashboardSidebar from './DashboardSidebar';
import DashboardHeader from './DashboardHeader';
import MainLayout from '../layout/MainLayout';
import { useAuth } from '../../hooks/useAuth';
import { ROUTES } from '../../constants/routes';
import { ROLES } from '../../constants/roles';

export default function DashboardLayout({ title, roleLabel, breadcrumbs = [], navItems = [], children }) {
  const [collapsed, setCollapsed] = useState(false);
  const [mobileOpen, setMobileOpen] = useState(false);
  const { roles, logout } = useAuth();
  const navigate = useNavigate();

  const isCustomerOnly =
    roles.includes(ROLES.CUSTOMER) &&
    !roles.some((r) =>
      [ROLES.SUPER_ADMIN, ROLES.ADMIN, ROLES.SUPPLIER, ROLES.DELIVERY_PARTNER].includes(r)
    );

  const handleLogout = async () => {
    await logout();
    navigate(ROUTES.LOGIN);
  };

  if (isCustomerOnly) {
    return (
      <MainLayout>
        <div className="mx-auto w-full max-w-7xl px-4 py-6 sm:px-6 lg:px-8">
          {(breadcrumbs.length > 0 || title) && (
            <div className="mb-6 border-b border-emerald-100 pb-4">
              {breadcrumbs.length > 0 && (
                <nav aria-label="Breadcrumb" className="mb-1 flex flex-wrap items-center gap-1.5 text-xs text-muted">
                  {breadcrumbs.map((crumb, idx) => (
                    <span key={crumb.label} className="inline-flex items-center gap-1.5">
                      {idx > 0 && <span aria-hidden="true">/</span>}
                      {crumb.to ? (
                        <Link to={crumb.to} className="font-medium hover:text-primary">
                          {crumb.label}
                        </Link>
                      ) : (
                        <span className="font-medium text-dark">{crumb.label}</span>
                      )}
                    </span>
                  ))}
                </nav>
              )}
              {title && (
                <h1 className="font-display text-2xl font-bold tracking-tight text-dark">
                  {title}
                </h1>
              )}
            </div>
          )}
          <div className="pb-10 md:pb-4">{children}</div>
        </div>
      </MainLayout>
    );
  }

  return (
    <div className="flex min-h-screen bg-mint-bg/30 text-dark">
      <DashboardSidebar
        navItems={navItems}
        roleLabel={roleLabel}
        collapsed={collapsed}
        onToggleCollapse={() => setCollapsed((p) => !p)}
        mobileOpen={mobileOpen}
        onCloseMobile={() => setMobileOpen(false)}
        onLogout={handleLogout}
      />
      <div className="flex min-w-0 flex-1 flex-col">
        <DashboardHeader
          title={title}
          breadcrumbs={breadcrumbs}
          onOpenMobileSidebar={() => setMobileOpen(true)}
        />
        <main className="flex-1 p-4 sm:p-6 lg:p-8">{children}</main>
      </div>
    </div>
  );
}
