import { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import {
  Bell,
  CheckCheck,
  ChevronDown,
  LayoutDashboard,
  LogOut,
  Menu,
  Shield,
  User,
} from 'lucide-react';
import { useAuth } from '../../hooks/useAuth';
import { userService } from '../../services/userService';
import { ROLE_DASHBOARDS } from '../../constants/roles';
import { ROUTES } from '../../constants/routes';
import ProfileAvatar from '../profile/ProfileAvatar';

export default function DashboardHeader({ title, breadcrumbs = [], onOpenMobileSidebar }) {
  const { user, roles, logout } = useAuth();
  const navigate = useNavigate();

  const [unreadCount, setUnreadCount] = useState(0);
  const [notifications, setNotifications] = useState([]);
  const [notifOpen, setNotifOpen] = useState(false);
  const [profileOpen, setProfileOpen] = useState(false);
  const [switcherOpen, setSwitcherOpen] = useState(false);

  const loadUnreadCount = async () => {
    try {
      const res = await userService.getUnreadNotificationCount();
      setUnreadCount(res?.data?.unreadCount || 0);
    } catch {
      // Non-fatal in header
    }
  };

  useEffect(() => {
    loadUnreadCount();
  }, []);

  const handleToggleNotifications = async () => {
    const next = !notifOpen;
    setNotifOpen(next);
    setProfileOpen(false);
    setSwitcherOpen(false);
    if (next) {
      try {
        const res = await userService.getNotifications(0, 6);
        setNotifications(res?.data?.content || []);
      } catch {
        setNotifications([]);
      }
    }
  };

  const handleMarkRead = async (id) => {
    try {
      await userService.markNotificationRead(id);
      setNotifications((prev) => prev.map((n) => (n.id === id ? { ...n, isRead: true } : n)));
      loadUnreadCount();
    } catch {
      // Ignore transient error
    }
  };

  const handleMarkAllRead = async () => {
    try {
      await userService.markAllNotificationsRead();
      setNotifications((prev) => prev.map((n) => ({ ...n, isRead: true })));
      setUnreadCount(0);
    } catch {
      // Ignore transient error
    }
  };

  const handleLogout = async () => {
    await logout();
    navigate(ROUTES.LOGIN);
  };

  const permittedDashboards = roles
    .filter((r) => ROLE_DASHBOARDS[r])
    .map((r) => ({ role: r, ...ROLE_DASHBOARDS[r] }));

  return (
    <header className="sticky top-0 z-30 border-b border-gray-100 bg-white/95 backdrop-blur print:hidden">
      <div className="flex h-16 items-center justify-between gap-4 px-4 sm:px-6">
        <div className="flex items-center gap-3">
          <button
            type="button"
            onClick={onOpenMobileSidebar}
            aria-label="Open navigation menu"
            className="rounded-xl p-2 text-dark hover:bg-mint-bg lg:hidden cursor-pointer"
          >
            <Menu className="h-5 w-5" aria-hidden="true" />
          </button>

          <div>
            {breadcrumbs.length > 0 && (
              <nav aria-label="Breadcrumb" className="hidden items-center gap-1.5 text-xs text-muted sm:flex">
                {breadcrumbs.map((crumb, idx) => (
                  <span key={crumb.label} className="inline-flex items-center gap-1.5">
                    {idx > 0 && <span>/</span>}
                    {crumb.to ? (
                      <Link to={crumb.to} className="hover:text-primary">
                        {crumb.label}
                      </Link>
                    ) : (
                      <span className="font-medium text-dark">{crumb.label}</span>
                    )}
                  </span>
                ))}
              </nav>
            )}
            <h1 className="font-display text-base font-bold text-dark sm:text-lg">{title}</h1>
          </div>
        </div>

        <div className="flex items-center gap-2 sm:gap-3">
          {/* Multi-role Dashboard Switcher */}
          {permittedDashboards.length > 1 && (
            <div className="relative">
              <button
                type="button"
                onClick={() => {
                  setSwitcherOpen((p) => !p);
                  setNotifOpen(false);
                  setProfileOpen(false);
                }}
                className="inline-flex items-center gap-1.5 rounded-xl border border-emerald-200 bg-mint-bg px-3 py-1.5 text-xs font-semibold text-primary hover:bg-emerald-100 cursor-pointer"
              >
                <LayoutDashboard className="h-3.5 w-3.5" aria-hidden="true" />
                <span className="hidden sm:inline">Switch Role</span>
                <ChevronDown className="h-3.5 w-3.5" aria-hidden="true" />
              </button>
              {switcherOpen && (
                <div className="absolute right-0 mt-2 w-56 rounded-2xl border border-gray-100 bg-white p-1.5 shadow-lg">
                  {permittedDashboards.map((dash) => (
                    <Link
                      key={dash.role}
                      to={dash.path}
                      onClick={() => setSwitcherOpen(false)}
                      className="block rounded-xl px-3 py-2 text-xs font-medium text-dark hover:bg-mint-bg hover:text-primary"
                    >
                      {dash.label}
                    </Link>
                  ))}
                </div>
              )}
            </div>
          )}

          {/* Notification Bell */}
          <div className="relative">
            <button
              type="button"
              onClick={handleToggleNotifications}
              aria-label="Notifications"
              className="relative inline-flex h-10 w-10 items-center justify-center rounded-xl text-dark transition hover:bg-mint-bg hover:text-primary cursor-pointer"
            >
              <Bell className="h-5 w-5" aria-hidden="true" />
              {unreadCount > 0 && (
                <span className="absolute right-1.5 top-1.5 flex h-4 min-w-4 items-center justify-center rounded-full bg-danger px-1 text-[10px] font-bold text-white">
                  {unreadCount > 9 ? '9+' : unreadCount}
                </span>
              )}
            </button>

            {notifOpen && (
              <div className="absolute right-0 mt-2 w-80 max-w-[90vw] rounded-2xl border border-gray-100 bg-white p-3 shadow-xl">
                <div className="flex items-center justify-between border-b border-gray-100 pb-2">
                  <span className="font-display text-sm font-bold text-dark">Notifications</span>
                  {unreadCount > 0 && (
                    <button
                      type="button"
                      onClick={handleMarkAllRead}
                      className="inline-flex items-center gap-1 text-xs font-semibold text-primary hover:underline cursor-pointer"
                    >
                      <CheckCheck className="h-3.5 w-3.5" aria-hidden="true" />
                      Mark all read
                    </button>
                  )}
                </div>
                <div className="mt-2 max-h-72 space-y-1.5 overflow-y-auto">
                  {notifications.length === 0 ? (
                    <p className="py-6 text-center text-xs text-muted">No notifications yet.</p>
                  ) : (
                    notifications.map((n) => (
                      <button
                        key={n.id}
                        type="button"
                        onClick={() => !n.isRead && handleMarkRead(n.id)}
                        className={`w-full rounded-xl p-2.5 text-left transition cursor-pointer ${
                          n.isRead ? 'bg-white hover:bg-gray-50' : 'bg-mint-bg/80 hover:bg-mint-bg'
                        }`}
                      >
                        <div className="flex items-center justify-between gap-2">
                          <span className="text-xs font-semibold text-dark">{n.title}</span>
                          {!n.isRead && <span className="h-2 w-2 rounded-full bg-primary" />}
                        </div>
                        <p className="mt-1 text-xs text-muted">{n.message}</p>
                      </button>
                    ))
                  )}
                </div>
              </div>
            )}
          </div>

          {/* Profile Dropdown */}
          <div className="relative">
            <button
              type="button"
              onClick={() => {
                setProfileOpen((p) => !p);
                setNotifOpen(false);
                setSwitcherOpen(false);
              }}
              className="inline-flex items-center gap-2 rounded-xl border border-gray-200 bg-white px-2.5 py-1.5 text-left hover:bg-gray-50 cursor-pointer"
            >
              <ProfileAvatar src={user?.profileImageUrl} fullName={user?.fullName} size="sm" />
              <span className="hidden max-w-[140px] truncate text-xs font-semibold text-dark sm:block">
                {user?.fullName}
              </span>
              <ChevronDown className="h-3.5 w-3.5 text-muted" aria-hidden="true" />
            </button>

            {profileOpen && (
              <div className="absolute right-0 mt-2 w-56 rounded-2xl border border-gray-100 bg-white p-1.5 shadow-xl">
                <div className="border-b border-gray-100 px-3 py-2">
                  <p className="truncate text-xs font-bold text-dark">{user?.fullName}</p>
                  <p className="truncate text-[11px] text-muted">{user?.email}</p>
                </div>
                <Link
                  to={ROUTES.PROFILE}
                  onClick={() => setProfileOpen(false)}
                  className="mt-1 flex items-center gap-2 rounded-xl px-3 py-2 text-xs font-medium text-dark hover:bg-mint-bg hover:text-primary"
                >
                  <User className="h-4 w-4" aria-hidden="true" />
                  My Profile
                </Link>
                <Link
                  to={ROUTES.PROFILE_SECURITY}
                  onClick={() => setProfileOpen(false)}
                  className="flex items-center gap-2 rounded-xl px-3 py-2 text-xs font-medium text-dark hover:bg-mint-bg hover:text-primary"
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
        </div>
      </div>
    </header>
  );
}
