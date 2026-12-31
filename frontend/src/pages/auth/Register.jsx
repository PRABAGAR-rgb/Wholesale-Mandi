import { Link } from 'react-router-dom';
import { ArrowLeft } from 'lucide-react';
import RoleSelector from '../../components/auth/RoleSelector';
import { ROUTES } from '../../constants/routes';

export default function Register() {
  return (
    <div className="mx-auto max-w-6xl px-4 py-12 sm:px-6 lg:px-8">
      <div className="mb-6 flex items-center justify-between">
        <Link
          to={ROUTES.HOME}
          className="inline-flex items-center gap-1.5 text-xs font-semibold text-primary hover:underline"
        >
          <ArrowLeft className="h-3.5 w-3.5" aria-hidden="true" />
          Back to Home
        </Link>
        <p className="text-xs text-muted">
          Already registered?{' '}
          <Link to={ROUTES.LOGIN} className="font-semibold text-primary hover:underline">
            Sign In
          </Link>
        </p>
      </div>

      <div className="mx-auto max-w-2xl text-center">
        <span className="text-xs font-semibold uppercase tracking-wider text-primary">
          Join FreshBulk
        </span>
        <h1 className="mt-1 font-display text-3xl font-bold text-dark sm:text-4xl">
          Choose Your Wholesale Account Type
        </h1>
        <p className="mt-2 text-sm text-muted sm:text-base">
          Select the role that best fits your business on the FreshBulk wholesale vegetable marketplace.
        </p>
      </div>

      <div className="mt-10">
        <RoleSelector />
      </div>
    </div>
  );
}
