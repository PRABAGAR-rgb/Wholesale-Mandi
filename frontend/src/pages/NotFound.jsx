import { ArrowLeft, Leaf } from 'lucide-react';
import Button from '../components/common/Button';
import { ROUTES } from '../constants';

export default function NotFound() {
  return (
    <div className="mx-auto flex max-w-2xl flex-col items-center px-4 py-20 text-center sm:px-6">
      <span className="flex h-14 w-14 items-center justify-center rounded-2xl bg-mint-bg text-primary">
        <Leaf className="h-7 w-7" aria-hidden="true" />
      </span>
      <p className="mt-4 font-display text-sm font-bold uppercase tracking-widest text-primary">
        Error 404
      </p>
      <h1 className="mt-2 font-display text-3xl font-bold text-dark sm:text-4xl">
        Page Not Found
      </h1>
      <p className="mt-3 text-sm text-muted sm:text-base">
        The FreshBulk page you requested does not exist or has been moved.
      </p>
      <div className="mt-8 flex flex-wrap justify-center gap-3">
        <Button to={ROUTES.HOME} variant="primary">
          <ArrowLeft className="h-4 w-4" aria-hidden="true" />
          Back to Home
        </Button>
        <Button to={ROUTES.PRODUCTS} variant="outline">
          Browse Vegetables
        </Button>
      </div>
    </div>
  );
}
