import Breadcrumb from '../components/common/Breadcrumb';

export default function PrivacyPolicy() {
  return (
    <div className="mx-auto max-w-4xl px-4 py-8 sm:px-6 lg:px-8">
      <Breadcrumb items={[{ label: 'Privacy Policy' }]} />
      <div className="rounded-2xl border border-gray-200 bg-white p-6 sm:p-8 shadow-xs space-y-4">
        <h1 className="font-display text-3xl font-bold text-dark">Privacy Policy (Template)</h1>
        <p className="text-xs font-semibold uppercase tracking-wider text-muted">
          Placeholder policy for FreshBulk development preview — customize legal text prior to production launch.
        </p>
        <p className="text-sm leading-relaxed text-gray-700">
          FreshBulk stores account details, business profiles, delivery addresses, saved wishlist
          entries, and security audit logs strictly in accordance with platform authentication and
          authorization controls. Passwords are hashed using BCrypt and refresh tokens are stored as
          cryptographic hashes in HttpOnly cookies.
        </p>
        <p className="text-sm leading-relaxed text-gray-700">
          Frontend cart previews store only non-sensitive product identifiers and quantities in
          browser storage and never persist JWT access tokens, passwords, or private customer
          details in localStorage.
        </p>
      </div>
    </div>
  );
}
