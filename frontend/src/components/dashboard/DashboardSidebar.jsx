import { useState } from 'react';
import { Link, NavLink, useLocation } from 'react-router-dom';
import { ChevronDown, ChevronLeft, ChevronRight, Leaf, LogOut, X } from 'lucide-react';
import { BRAND } from '../../constants';
import { ROUTES } from '../../constants/routes';

export default function DashboardSidebar({
  navItems = [],
  roleLabel,
  collapsed,
  onToggleCollapse,
  mobileOpen,
  onCloseMobile,
  onLogout,
}) {
  const location = useLocation();
  const [collapsedGroups, setCollapsedGroups] = useState({});

  const toggleGroup = (groupName) => {
    setCollapsedGroups((prev) => ({ ...prev, [groupName]: !prev[groupName] }));
  };

  const renderNavItem = (item) => {
    const Icon = item.icon;
    if (item.upcoming) {
      return (
        <div
          key={item.label}
          title="Coming in a future phase"
          className="flex items-center justify-between gap-2.5 rounded-xl px-3 py-2.5 text-sm font-medium text-muted/80"
        >
          <span className="flex items-center gap-3 overflow-hidden">
            <Icon className="h-4 w-4 shrink-0" aria-hidden="true" />
            {!collapsed && <span className="truncate">{item.label}</span>}
          </span>
          {!collapsed && (
            <span className="rounded-full bg-amber-100 px-2 py-0.5 text-[10px] font-semibold text-amber-800">
              Soon
            </span>
          )}
        </div>
      );
    }

    return (
      <NavLink
        key={item.to || item.label}
        to={item.to}
        end={item.end}
        onClick={onCloseMobile}
        className={({ isActive }) =>
          `flex items-center gap-3 rounded-xl px-3 py-2.5 text-sm font-medium transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary ${
            isActive
              ? 'bg-primary text-white shadow-sm'
              : 'text-dark hover:bg-mint-bg hover:text-primary'
          }`
        }
      >
        <Icon className="h-4 w-4 shrink-0" aria-hidden="true" />
        {!collapsed && <span className="truncate">{item.label}</span>}
      </NavLink>
    );
  };

  const sidebarContent = (
    <div className="flex h-full flex-col justify-between bg-white">
      <div>
        <div className="flex h-16 items-center justify-between border-b border-gray-100 px-4">
          <Link to={ROUTES.HOME} className="inline-flex items-center gap-2.5 overflow-hidden">
            <span className="flex h-9 w-9 shrink-0 items-center justify-center rounded-xl bg-primary text-white">
              <Leaf className="h-5 w-5 text-secondary" aria-hidden="true" />
            </span>
            {!collapsed && (
              <div className="leading-tight">
                <span className="block font-display text-base font-bold text-primary">
                  {BRAND.name}
                </span>
                {roleLabel && (
                  <span className="block text-[10px] font-semibold uppercase tracking-wider text-muted">
                    {roleLabel}
                  </span>
                )}
              </div>
            )}
          </Link>

          <button
            type="button"
            onClick={onToggleCollapse}
            aria-label={collapsed ? 'Expand sidebar' : 'Collapse sidebar'}
            className="hidden rounded-lg p-1.5 text-muted hover:bg-gray-100 lg:inline-flex cursor-pointer"
          >
            {collapsed ? (
              <ChevronRight className="h-4 w-4" aria-hidden="true" />
            ) : (
              <ChevronLeft className="h-4 w-4" aria-hidden="true" />
            )}
          </button>

          <button
            type="button"
            onClick={onCloseMobile}
            aria-label="Close sidebar"
            className="rounded-lg p-1.5 text-muted hover:bg-gray-100 lg:hidden cursor-pointer"
          >
            <X className="h-5 w-5" aria-hidden="true" />
          </button>
        </div>

        <nav aria-label="Dashboard Sidebar" className="max-h-[calc(100vh-8.5rem)] space-y-3 overflow-y-auto p-3">
          {(() => {
            const ungrouped = navItems.filter((i) => !i.group);
            const groupOrder = [];
            const groupsMap = {};
            navItems.filter((i) => i.group).forEach((item) => {
              if (!groupsMap[item.group]) {
                groupsMap[item.group] = [];
                groupOrder.push(item.group);
              }
              groupsMap[item.group].push(item);
            });

            return (
              <>
                <div className="space-y-1">{ungrouped.map(renderNavItem)}</div>
                {groupOrder.map((groupName) => {
                  const groupItems = groupsMap[groupName];
                  const containsActive = groupItems.some((i) => i.to && location.pathname.startsWith(i.to));
                  const isClosed = !collapsed && !containsActive && collapsedGroups[groupName];
                  return (
                    <div key={groupName} className="space-y-1 pt-1">
                      {!collapsed && (
                        <button
                          type="button"
                          onClick={() => toggleGroup(groupName)}
                          className="flex w-full items-center justify-between px-3 py-1 text-[11px] font-bold uppercase tracking-wider text-muted hover:text-primary cursor-pointer"
                        >
                          <span>{groupName}</span>
                          <ChevronDown
                            className={`h-3.5 w-3.5 transition-transform ${isClosed ? '-rotate-90' : ''}`}
                            aria-hidden="true"
                          />
                        </button>
                      )}
                      {!isClosed && <div className="space-y-1">{groupItems.map(renderNavItem)}</div>}
                    </div>
                  );
                })}
              </>
            );
          })()}
        </nav>
      </div>

      <div className="border-t border-gray-100 p-3">
        <button
          type="button"
          onClick={onLogout}
          className="flex w-full items-center gap-3 rounded-xl px-3 py-2.5 text-sm font-semibold text-danger transition hover:bg-red-50 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-danger cursor-pointer"
        >
          <LogOut className="h-4 w-4 shrink-0" aria-hidden="true" />
          {!collapsed && <span>Logout</span>}
        </button>
      </div>
    </div>
  );

  return (
    <>
      {/* Desktop Sidebar */}
      <aside
        className={`hidden shrink-0 border-r border-gray-100 bg-white transition-all duration-200 lg:block print:hidden ${
          collapsed ? 'w-20' : 'w-64'
        }`}
      >
        {sidebarContent}
      </aside>

      {/* Mobile Drawer */}
      {mobileOpen && (
        <div className="fixed inset-0 z-50 flex lg:hidden print:hidden">
          <div
            className="fixed inset-0 bg-black/40"
            onClick={onCloseMobile}
            aria-hidden="true"
          />
          <aside className="relative z-10 w-72 max-w-[85vw] shadow-xl">
            {sidebarContent}
          </aside>
        </div>
      )}
    </>
  );
}
