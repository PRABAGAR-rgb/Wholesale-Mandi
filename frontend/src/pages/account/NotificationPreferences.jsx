import { useEffect, useState } from 'react';
import { BellRing, CheckCircle2, Lock, Mail, Save } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { getNavConfigForRoles } from '../../components/dashboard/dashboardNavConfig';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import { emailService } from '../../services/emailService';
import { useAuth } from '../../hooks/useAuth';

export default function NotificationPreferences() {
  const { roles, permissions } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles, permissions);

  const [prefs, setPrefs] = useState({
    loginAlertEnabled: true,
    promotionalEmailEnabled: false,
    marketPriceAlertEnabled: false,
    productAvailabilityAlertEnabled: false,
  });
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');
  const [savedNotice, setSavedNotice] = useState('');

  useEffect(() => {
    const controller = new AbortController();
    (async () => {
      try {
        const res = await emailService.getNotificationPreferences(controller.signal);
        if (res?.data) {
          setPrefs({
            loginAlertEnabled: Boolean(res.data.loginAlertEnabled),
            promotionalEmailEnabled: Boolean(res.data.promotionalEmailEnabled),
            marketPriceAlertEnabled: Boolean(res.data.marketPriceAlertEnabled),
            productAvailabilityAlertEnabled: Boolean(res.data.productAvailabilityAlertEnabled),
          });
        }
      } catch (err) {
        if (!err?.isCanceled) {
          setError(err?.message || 'Unable to load email notification preferences.');
        }
      } finally {
        if (!controller.signal.aborted) {
          setLoading(false);
        }
      }
    })();
    return () => controller.abort();
  }, []);

  const handleToggle = (key) => {
    setSavedNotice('');
    setPrefs((prev) => ({ ...prev, [key]: !prev[key] }));
  };

  const handleSave = async (e) => {
    e.preventDefault();
    if (saving) return;
    setError('');
    setSavedNotice('');
    setSaving(true);
    try {
      const res = await emailService.updateNotificationPreferences(prefs);
      if (res?.data) {
        setPrefs({
          loginAlertEnabled: Boolean(res.data.loginAlertEnabled),
          promotionalEmailEnabled: Boolean(res.data.promotionalEmailEnabled),
          marketPriceAlertEnabled: Boolean(res.data.marketPriceAlertEnabled),
          productAvailabilityAlertEnabled: Boolean(res.data.productAvailabilityAlertEnabled),
        });
      }
      setSavedNotice('Email notification preferences saved.');
    } catch (err) {
      setError(err?.message || 'Unable to update notification preferences.');
    } finally {
      setSaving(false);
    }
  };

  return (
    <DashboardLayout
      title="Email Notification Preferences"
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'Profile', to: '/profile' }, { label: 'Notifications' }]}
      navItems={navItems}
    >
      <div className="space-y-6">
        <div className="rounded-2xl border border-emerald-200 bg-mint-bg/60 p-5 text-sm text-primary-dark">
          <div className="flex items-start gap-3">
            <Lock className="mt-0.5 h-5 w-5 shrink-0 text-primary" aria-hidden="true" />
            <div>
              <p className="font-semibold">Essential Transactional &amp; Security Emails</p>
              <p className="mt-1 text-xs text-muted">
                Email verification OTPs, password reset codes, password change alerts, and account approval notices remain enabled to protect your wholesale account.
              </p>
            </div>
          </div>
        </div>

        <form onSubmit={handleSave} className="rounded-2xl border border-gray-100 bg-white p-6 shadow-sm">
          <div className="flex items-center gap-2.5">
            <BellRing className="h-5 w-5 text-primary" aria-hidden="true" />
            <h2 className="font-display text-lg font-bold text-dark">Optional &amp; Alert Preferences</h2>
          </div>

          {error && (
            <div className="mt-4">
              <ErrorMessage message={error} />
            </div>
          )}
          {savedNotice && (
            <div className="mt-4 flex items-center gap-2 rounded-xl border border-emerald-200 bg-mint-bg px-4 py-2.5 text-xs font-semibold text-primary">
              <CheckCircle2 className="h-4 w-4 text-secondary" aria-hidden="true" />
              {savedNotice}
            </div>
          )}

          {loading ? (
            <div className="py-8">
              <LoadingSpinner label="Loading notification preferences..." />
            </div>
          ) : (
            <div className="mt-5 space-y-4">
              {[
                {
                  key: 'loginAlertEnabled',
                  title: 'New Login Security Alerts',
                  desc: 'Receive an email alert when a new sign-in session starts on your account (recommended).',
                  badge: 'Security',
                },
                {
                  key: 'marketPriceAlertEnabled',
                  title: 'Market Price Alerts (Future)',
                  desc: 'Opt in to future daily mandi price change digests when alerts launch.',
                  badge: 'Optional',
                },
                {
                  key: 'productAvailabilityAlertEnabled',
                  title: 'Product Availability Alerts (Future)',
                  desc: 'Opt in to future notifications when seasonal stock becomes available.',
                  badge: 'Optional',
                },
                {
                  key: 'promotionalEmailEnabled',
                  title: 'Promotional Wholesale Emails',
                  desc: 'Receive occasional wholesale marketplace announcements and seasonal offers with your consent.',
                  badge: 'Marketing',
                },
              ].map((item) => (
                <label
                  key={item.key}
                  className="flex items-start justify-between gap-4 rounded-xl border border-gray-100 bg-surface p-4 cursor-pointer hover:border-emerald-200"
                >
                  <div>
                    <div className="flex items-center gap-2">
                      <Mail className="h-4 w-4 text-primary" aria-hidden="true" />
                      <span className="text-sm font-bold text-dark">{item.title}</span>
                      <span className="rounded-full bg-mint-bg px-2 py-0.5 text-[11px] font-semibold text-primary">
                        {item.badge}
                      </span>
                    </div>
                    <p className="mt-1 text-xs text-muted">{item.desc}</p>
                  </div>
                  <input
                    type="checkbox"
                    checked={prefs[item.key]}
                    onChange={() => handleToggle(item.key)}
                    aria-label={item.title}
                    className="mt-1 h-4 w-4 rounded border-gray-300 text-primary focus:ring-primary"
                  />
                </label>
              ))}

              <div className="pt-2">
                <button
                  type="submit"
                  disabled={saving}
                  className="inline-flex items-center gap-2 rounded-xl bg-primary px-5 py-2.5 text-sm font-semibold text-white hover:bg-primary-dark disabled:opacity-60 cursor-pointer"
                >
                  <Save className="h-4 w-4" aria-hidden="true" />
                  {saving ? 'Saving...' : 'Save Preferences'}
                </button>
              </div>
            </div>
          )}
        </form>
      </div>
    </DashboardLayout>
  );
}
